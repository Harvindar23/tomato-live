package com.tomato.live.payment;

import com.tomato.live.auth.ActorIdentity;
import com.tomato.live.auth.ActorRealm;
import com.tomato.live.auth.ActorRole;
import com.tomato.live.common.ApiException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class PaymentService {
    private final PaymentRepository payments;

    PaymentService(PaymentRepository payments) {
        this.payments = payments;
    }

    @Transactional
    public void accept(PaymentEvent event) {
        if (!"payment.succeeded".equals(event.type())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "UNSUPPORTED_EVENT", "Expected payment.succeeded.");
        }
        var order = lockOrder(event.data().orderId());
        if (order.realm() != ActorRealm.EVAL) {
            throw orderNotFound();
        }
        if (!payments.recordEvent(event, "EVAL")) {
            throw new ApiException(HttpStatus.CONFLICT, "DUPLICATE_PAYMENT_EVENT", "This payment event was processed.");
        }
        validatePayment(event, order);
        payments.markPaid(event.data().orderId());
    }

    @Transactional
    public void mockCheckout(UUID id, ActorIdentity actor) {
        if (actor.role() != ActorRole.CUSTOMER) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only the customer can pay for this order.");
        }
        var order = lockOrder(id);
        if (order.realm() == ActorRealm.EVAL || !order.customerId().equals(actor.id())) {
            throw orderNotFound();
        }
        if (order.paid()) {
            return;
        }
        var event = new PaymentEvent(id.toString(), "payment.succeeded", new PaymentEvent.Data(id, order.total()));
        validatePayment(event, order);
        payments.recordEvent(event, "WORKSPACE_MOCK");
        payments.markPaid(id);
    }

    private PaymentRepository.PayableOrder lockOrder(UUID id) {
        return payments.lockOrder(id).orElseThrow(PaymentService::orderNotFound);
    }

    private static ApiException orderNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order does not exist.");
    }

    private void validatePayment(PaymentEvent event, PaymentRepository.PayableOrder order) {
        if (!"PLACED".equals(order.status()) || order.paid()) {
            throw new ApiException(HttpStatus.CONFLICT, "ORDER_NOT_PAYABLE", "Order can no longer be paid.");
        }
        if (order.total().compareTo(event.data().amount()) != 0) {
            throw new ApiException(HttpStatus.CONFLICT, "PAYMENT_AMOUNT_MISMATCH", "Amount differs from the order total.");
        }
    }
}
