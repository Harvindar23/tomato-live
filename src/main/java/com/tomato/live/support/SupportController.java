package com.tomato.live.support;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.tomato.live.auth.ActorIdentity;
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
        return support.ask(ActorIdentity.from(token), question.orderId(), question.question());
    }

    record Question(@JsonProperty("order_id") @NotNull UUID orderId, @NotBlank @Size(max = 500) String question) {
    }

}
