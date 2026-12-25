package com.tomato.live.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
public class JwtTokens {
    public static final String ISSUER = "tomato-live";
    private static final Duration LIFETIME = Duration.ofHours(8);
    private final JwtEncoder encoder;

    public JwtTokens(JwtEncoder encoder) {
        this.encoder = encoder;
    }

    public String issue(UUID actorId, ActorRole role) {
        return issue(actorId, role, ActorRealm.EVAL);
    }

    String issue(UUID actorId, ActorRole role, ActorRealm realm) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(actorId.toString())
                .issuedAt(now)
                .expiresAt(now.plus(LIFETIME))
                .claim("roles", List.of(role.name()))
                .claim("realm", realm.name())
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
