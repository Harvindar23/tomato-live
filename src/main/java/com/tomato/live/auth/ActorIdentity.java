package com.tomato.live.auth;

import com.tomato.live.common.ApiException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

public record ActorIdentity(UUID id, ActorRole role) {
    public static ActorIdentity from(JwtAuthenticationToken authentication) {
        try {
            var roles = authentication.getToken().getClaimAsStringList("roles");
            if (roles != null && roles.size() == 1 && authentication.getToken().getSubject() != null) {
                return new ActorIdentity(UUID.fromString(authentication.getToken().getSubject()),
                        ActorRole.valueOf(roles.getFirst()));
            }
        } catch (IllegalArgumentException ignored) {
            throw invalidIdentity();
        }
        throw invalidIdentity();
    }

    private static ApiException invalidIdentity() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Token does not identify a valid actor.");
    }
}
