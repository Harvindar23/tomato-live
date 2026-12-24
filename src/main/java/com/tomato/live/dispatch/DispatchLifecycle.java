package com.tomato.live.dispatch;

import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class DispatchLifecycle {
    private final DispatchQueue queue;
    private final OfferRepository offers;
    private final DispatchRepository dispatch;

    DispatchLifecycle(DispatchQueue queue, OfferRepository offers, DispatchRepository dispatch) {
        this.queue = queue;
        this.offers = offers;
        this.dispatch = dispatch;
    }

    public void requestAssignment(UUID orderId) {
        queue.enqueue(orderId);
    }

    public void releaseOrder(UUID orderId, UUID assignedRider) {
        if (assignedRider == null) {
            offers.cancelPending(orderId).ifPresent(dispatch::release);
            return;
        }
        dispatch.release(assignedRider);
    }
}
