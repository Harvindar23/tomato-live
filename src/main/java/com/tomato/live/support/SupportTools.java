package com.tomato.live.support;

import com.tomato.live.auth.ActorIdentity;
import com.tomato.live.tracking.TrackingService;
import com.tomato.live.tracking.TrackingSnapshot;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
class SupportTools {
    private final TrackingService tracking;
    private final SupportFactsRepository facts;

    SupportTools(TrackingService tracking, SupportFactsRepository facts) {
        this.tracking = tracking;
        this.facts = facts;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Result execute(SupportTool tool, UUID orderId, ActorIdentity customer) {
        var snapshot = tracking.forSupport(orderId, customer);
        var receipt = facts.find(orderId);
        var delay = DelayReason.from(snapshot, receipt);
        String answer = switch (tool) {
            case RECEIPT -> (receipt.items() == null ? "" : receipt.items() + ". ")
                    + "Total ₹" + receipt.total().toPlainString() + ". "
                    + (receipt.paid() ? "Payment received." : "No successful payment recorded.");
            case HELP -> "I can check delivery status, ETA, delays and payment for this order. I can’t change it.";
            case ORDER_STATUS -> summarize(snapshot, delay);
            case DELAY_REASON -> delay.explanation() + " " + summarize(snapshot, delay);
        };
        return new Result(answer, snapshot, delay);
    }

    private String summarize(TrackingSnapshot order, DelayReason delay) {
        String status = switch (order.status()) {
            case "PLACED" -> "Your order has been placed.";
            case "ACCEPTED" -> "The restaurant accepted your order.";
            case "READY" -> order.riderId() == null ? "Your order is ready." : "Your order is ready and a rider is assigned.";
            case "PICKED_UP" -> "Your rider picked up your order.";
            case "DELIVERED" -> "Your order was delivered.";
            case "CANCELLED" -> "Your order was cancelled.";
            default -> throw new IllegalStateException("Unknown order status.");
        };
        if (order.etaSeconds() != null && order.etaSeconds() > 0) {
            return status + " Estimated arrival in " + Math.ceilDiv(order.etaSeconds(), 60) + " min.";
        }
        return delay == DelayReason.RIDER_LOCATION_STALE ? status + " The rider's latest location is unavailable." : status;
    }

    record Result(String answer, TrackingSnapshot snapshot, DelayReason delay) {
    }
}
