package com.tomato.live.support;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.tomato.live.auth.ActorIdentity;
import com.tomato.live.auth.ActorRole;
import com.tomato.live.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@SecurityRequirement(name = "bearerAuth")
class SupportController {
    private final SupportService support;

    SupportController(SupportService support) {
        this.support = support;
    }

    @PostMapping("/api/support/ask")
    SupportAnswer ask(JwtAuthenticationToken token, @RequestBody @Valid Question question) {
        var actor = ActorIdentity.from(token);
        if (actor.role() != ActorRole.CUSTOMER) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "FORBIDDEN", "Only customers can ask about their orders.");
        }
        return support.ask(actor, question.orderId(), question.question());
    }

    @PostMapping("/api/admin/orders/{id}/delay")
    SupportAnswer delay(JwtAuthenticationToken token, @PathVariable UUID id) {
        return support.ask(ActorIdentity.from(token), id, "Why is this order delayed?");
    }

    record Question(@JsonProperty("order_id") @NotNull UUID orderId, @NotBlank @Size(max = 500) String question) {
    }

}
