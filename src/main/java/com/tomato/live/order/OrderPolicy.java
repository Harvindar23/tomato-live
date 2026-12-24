package com.tomato.live.order;

import com.tomato.live.auth.ActorIdentity;
import com.tomato.live.auth.ActorRole;
import com.tomato.live.common.ApiException;
import org.springframework.http.HttpStatus;

final class OrderPolicy {
    private OrderPolicy() {
    }

    static void requireCustomer(ActorIdentity actor) {
        if (actor.role() != ActorRole.CUSTOMER) {
            throw forbidden();
        }
    }

    static void requireReadAccess(Order order, ActorIdentity actor) {
        boolean allowed = switch (actor.role()) {
            case CUSTOMER -> actor.id().equals(order.customerId());
            case RESTAURANT -> actor.id().equals(order.restaurantId());
            case RIDER -> actor.id().equals(order.riderId());
            case ADMIN -> true;
        };
        if (!allowed) {
            throw forbidden();
        }
    }

    static void validateTransition(Order order, ActorIdentity actor, OrderStatus next) {
        requireReadAccess(order, actor);
        if (!mayRequest(actor.role(), next)) {
            throw forbidden();
        }
        if (!isLegal(order.status(), next, actor.role())) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_TRANSITION",
                    "Cannot change an order from " + order.status() + " to " + next + ".");
        }
        if (next == OrderStatus.ACCEPTED && order.paidAt() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "PAYMENT_REQUIRED", "Payment must succeed before acceptance.");
        }
    }

    private static boolean mayRequest(ActorRole role, OrderStatus next) {
        return switch (next) {
            case ACCEPTED, READY -> role == ActorRole.RESTAURANT;
            case PICKED_UP, DELIVERED -> role == ActorRole.RIDER;
            case CANCELLED -> role != ActorRole.RIDER;
            case PLACED -> false;
        };
    }

    private static boolean isLegal(OrderStatus current, OrderStatus next, ActorRole role) {
        return switch (next) {
            case ACCEPTED -> current == OrderStatus.PLACED;
            case READY -> current == OrderStatus.ACCEPTED;
            case PICKED_UP -> current == OrderStatus.READY;
            case DELIVERED -> current == OrderStatus.PICKED_UP;
            case CANCELLED -> current == OrderStatus.PLACED
                    || (role != ActorRole.CUSTOMER && (current == OrderStatus.ACCEPTED || current == OrderStatus.READY));
            case PLACED -> false;
        };
    }

    private static ApiException forbidden() {
        return new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "This actor cannot perform that order action.");
    }
}
