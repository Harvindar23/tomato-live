package com.tomato.live.dispatch;

import com.tomato.live.rider.RiderLocationRepository;
import java.util.HashSet;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DispatchWorker {
    private final DispatchQueue queue;
    private final DispatchRepository dispatch;
    private final OfferRepository offers;
    private final RiderLocationRepository locations;
    private final int radiusMeters;

    DispatchWorker(DispatchQueue queue, DispatchRepository dispatch, OfferRepository offers,
                   RiderLocationRepository locations, @Value("${tomato.dispatch.radius-meters:5000}") int radiusMeters) {
        this.queue = queue;
        this.dispatch = dispatch;
        this.offers = offers;
        this.locations = locations;
        this.radiusMeters = radiusMeters;
    }

    @Transactional
    public boolean processOne() {
        var job = queue.claim();
        if (job.isEmpty()) {
            return false;
        }

        handle(job.get());
        return true;
    }

    private void handle(DispatchQueue.Job job) {
        var order = dispatch.lockOrder(job.orderId());
        if (!order.awaitingAssignment()) {
            queue.remove(job.orderId());
            return;
        }
        if (finishPreviousOffer(job.orderId())) {
            offerNearest(job, order);
        }
    }

    private boolean finishPreviousOffer(UUID orderId) {
        var pending = offers.pending(orderId);
        if (pending.isEmpty()) {
            return true;
        }

        var expiredRider = offers.expire(pending.get().id());
        if (expiredRider.isPresent()) {
            dispatch.release(expiredRider.get());
            return true;
        }
        queue.waitUntil(orderId, pending.get().expiresAt());
        return false;
    }

    private void offerNearest(DispatchQueue.Job job, DispatchRepository.DispatchOrder order) {
        var tried = new HashSet<>(offers.triedRiders(job.orderId(), job.round()));
        var candidates = locations.nearestOnlineRiders(order.lat(), order.lng(), radiusMeters, order.realm());
        for (UUID rider : candidates) {
            if (!tried.contains(rider) && dispatch.reserve(rider)) {
                queue.waitUntil(job.orderId(), offers.create(job.orderId(), rider, job.round()));
                return;
            }
        }
        queue.retry(job.orderId(), !tried.isEmpty() && tried.containsAll(candidates));
    }
}
