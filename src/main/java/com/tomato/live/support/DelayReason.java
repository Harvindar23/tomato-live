package com.tomato.live.support;

import com.tomato.live.tracking.TrackingSnapshot;

enum DelayReason {
    PAYMENT_PENDING("Payment is still pending."),
    AWAITING_RESTAURANT("The paid order is waiting for the restaurant to accept it."),
    PREPARING("The restaurant is preparing the order."),
    AWAITING_RIDER("The order is ready and is waiting for a rider to accept."),
    OFFER_TIMEOUT("A rider offer expired, and the order is waiting for a rider to accept."),
    RIDER_LOCATION_STALE("There is no recent rider location, so the ETA is unavailable."),
    NO_CONFIRMED_DELAY("The tracker has no confirmed reason for a delay.");

    private final String explanation;

    DelayReason(String explanation) {
        this.explanation = explanation;
    }

    String explanation() {
        return explanation;
    }

    static DelayReason from(TrackingSnapshot order, SupportFactsRepository.Facts facts) {
        return switch (order.status()) {
            case "PLACED" -> facts.paid() ? AWAITING_RESTAURANT : PAYMENT_PENDING;
            case "ACCEPTED" -> PREPARING;
            case "READY" -> dispatchReason(order, facts);
            case "PICKED_UP" -> order.rider() == null ? RIDER_LOCATION_STALE : NO_CONFIRMED_DELAY;
            default -> NO_CONFIRMED_DELAY;
        };
    }

    private static DelayReason dispatchReason(TrackingSnapshot order, SupportFactsRepository.Facts facts) {
        if (order.riderId() == null) {
            return facts.expiredOffers() > 0 ? OFFER_TIMEOUT : AWAITING_RIDER;
        }
        return order.rider() == null ? RIDER_LOCATION_STALE : NO_CONFIRMED_DELAY;
    }
}
