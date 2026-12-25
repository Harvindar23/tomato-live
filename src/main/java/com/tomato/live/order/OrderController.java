package com.tomato.live.order;

import com.tomato.live.auth.ActorIdentity;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
@SecurityRequirement(name = "bearerAuth")
class OrderController {
    private final OrderService orders;

    OrderController(OrderService orders) {
        this.orders = orders;
    }

    @GetMapping
    List<OrderResponse> list(JwtAuthenticationToken token) {
        return orders.list(ActorIdentity.from(token));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    OrderResponse create(JwtAuthenticationToken token,
                         @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128) String key,
                         @Valid @RequestBody OrderRequests.Create request) {
        return orders.create(ActorIdentity.from(token), key, request);
    }

    @GetMapping("/{id}")
    OrderResponse get(@PathVariable UUID id, JwtAuthenticationToken token) {
        return orders.get(id, ActorIdentity.from(token));
    }

    @PostMapping("/{id}/status")
    OrderResponse updateStatus(@PathVariable UUID id, JwtAuthenticationToken token,
                               @Valid @RequestBody OrderRequests.Status request) {
        return orders.transition(id, ActorIdentity.from(token), request.status());
    }
}
