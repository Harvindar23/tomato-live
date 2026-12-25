package com.tomato.live.payment;

import com.tomato.live.auth.ActorIdentity;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@SecurityRequirement(name = "bearerAuth")
@ConditionalOnProperty(name = "tomato.workspace.mock-payments", havingValue = "true")
class MockCheckoutController {
    private final PaymentService payments;

    MockCheckoutController(PaymentService payments) {
        this.payments = payments;
    }

    @PostMapping("/api/orders/{id}/mock-payment")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void pay(@PathVariable UUID id, JwtAuthenticationToken token) {
        payments.mockCheckout(id, ActorIdentity.from(token));
    }
}
