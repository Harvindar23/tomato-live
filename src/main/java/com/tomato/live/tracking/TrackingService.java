package com.tomato.live.tracking;

import com.tomato.live.auth.ActorIdentity;
import com.tomato.live.auth.ActorRole;
import com.tomato.live.common.ApiException;
import com.tomato.live.tracking.TrackingRepository.TrackingOrder;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class TrackingService {
    private final TrackingRepository repository;
    private final EtaEstimator eta;

    TrackingService(TrackingRepository repository, EtaEstimator eta) {
        this.repository = repository;
        this.eta = eta;
    }

    public TrackingSnapshot forCustomer(UUID id, ActorIdentity customer) {
        var order = repository.find(Set.of(id)).stream().findFirst().orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order does not exist."));
        if (customer.role() != ActorRole.CUSTOMER || !customer.id().equals(order.customerId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only the order owner can track this order.");
        }
        return snapshot(order);
    }

    Map<UUID, TrackingSnapshot> snapshots(Set<UUID> ids) {
        return repository.find(ids).stream().map(this::snapshot)
                .collect(Collectors.toMap(TrackingSnapshot::orderId, Function.identity()));
    }

    private TrackingSnapshot snapshot(TrackingOrder order) {
        return new TrackingSnapshot(order.id(), order.status(), order.riderId(), order.rider(), eta.estimate(order));
    }
}
