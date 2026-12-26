package com.tomato.live.order;

import com.tomato.live.auth.ActorIdentity;
import com.tomato.live.auth.DeliveryArea;
import com.tomato.live.auth.ActorRepository;
import com.tomato.live.auth.ActorRole;
import com.tomato.live.auth.ActorRealm;
import com.tomato.live.common.ApiException;
import com.tomato.live.dispatch.DispatchLifecycle;
import java.util.UUID;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class OrderService {
    private final DeliveryArea area;
    private final Menu menu;
    private final OrderRepository orders;
    private final ActorRepository actors;
    private final DispatchLifecycle dispatch;

    OrderService(OrderRepository orders, ActorRepository actors, DispatchLifecycle dispatch, Menu menu, DeliveryArea area) {
        this.area = area;
        this.menu = menu;
        this.orders = orders;
        this.actors = actors;
        this.dispatch = dispatch;
    }

    @Transactional
    public OrderResponse create(ActorIdentity customer, String key, OrderRequests.Create request) {
        OrderPolicy.requireCustomer(customer);
        requireRegisteredActor(customer);
        if (!actors.isRestaurantFor(request.restaurantId(), customer.id())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RESTAURANT", "Restaurant does not exist.");
        }
        var previous = orders.findByKey(customer.id(), key);
        if (previous.isPresent()) {
            return OrderResponse.from(checkReplay(previous.get(), request));
        }
        String ticket = null;
        if (request.items() != null || actors.realm(customer.id()).orElseThrow() != ActorRealm.EVAL) {
            area.requireDelivery(request.restaurantId(), request.deliveryLat(), request.deliveryLng());
            ticket = menu.ticket(request);
        }
        Order order = orders.insert(customer.id(), key, request, ticket)
                .map(created -> recordCreation(created, customer.id()))
                .orElseGet(() -> checkReplay(orders.findByKey(customer.id(), key).orElseThrow(), request));
        return OrderResponse.from(order);
    }

    public OrderResponse get(UUID orderId, ActorIdentity actor) {
        Order order = orders.findById(orderId).orElseThrow(OrderService::notFound);
        requireSameRealm(order, actor);
        OrderPolicy.requireReadAccess(order, actor);
        return OrderResponse.from(order);
    }

    public List<OrderResponse> list(ActorIdentity actor) {
        requireRegisteredActor(actor);
        return orders.list(actor).stream().map(OrderResponse::from).toList();
    }

    @Transactional
    public OrderResponse transition(UUID orderId, ActorIdentity actor, OrderStatus next) {
        requireRegisteredActor(actor);
        Order order = orders.lockById(orderId).orElseThrow(OrderService::notFound);
        requireSameRealm(order, actor);
        OrderPolicy.validateTransition(order, actor, next);
        Order updated = orders.setStatus(orderId, next);
        orders.appendStatus(orderId, next, actor.id());
        updateDispatch(updated);
        return OrderResponse.from(updated);
    }

    private void requireSameRealm(Order order, ActorIdentity actor) {
        if (actor.role() == ActorRole.ADMIN && !actors.realm(order.customerId()).equals(actors.realm(actor.id()))) {
            throw notFound();
        }
    }

    private void updateDispatch(Order order) {
        switch (order.status()) {
            case READY -> dispatch.requestAssignment(order.id());
            case CANCELLED, DELIVERED -> dispatch.releaseOrder(order.id(), order.riderId());
            default -> { }
        }
    }

    private void requireRegisteredActor(ActorIdentity actor) {
        if (!actors.exists(actor.id(), actor.role())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "This actor is not registered.");
        }
    }

    private Order recordCreation(Order order, UUID customerId) {
        orders.appendStatus(order.id(), OrderStatus.PLACED, customerId);
        return order;
    }

    private Order checkReplay(Order existing, OrderRequests.Create request) {
        if (!existing.matches(request)) {
            throw new ApiException(HttpStatus.CONFLICT, "IDEMPOTENCY_CONFLICT",
                    "Use a new idempotency key for a different order.");
        }
        return existing;
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order does not exist.");
    }
}
