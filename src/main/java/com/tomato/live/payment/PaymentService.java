package com.tomato.live.payment;

import com.tomato.live.common.ApiException;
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
        var order = payments.lockOrder(event.data().orderId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order does not exist."));
        if (!payments.recordEvent(event)) {
            throw new ApiException(HttpStatus.CONFLICT, "DUPLICATE_PAYMENT_EVENT", "This payment event was processed.");
        }
        validatePayment(event, order);
        payments.markPaid(event.data().orderId());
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
