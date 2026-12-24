package com.tomato.live.tracking;

import com.tomato.live.auth.ActorIdentity;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@SecurityRequirement(name = "bearerAuth")
class TrackingController {
    private final TrackingService tracking;
    private final TrackingStreams streams;

    TrackingController(TrackingService tracking, TrackingStreams streams) {
        this.tracking = tracking;
        this.streams = streams;
    }

    @GetMapping(path = "/api/orders/{id}/track", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    ResponseEntity<SseEmitter> track(@PathVariable UUID id, JwtAuthenticationToken token) {
        var snapshot = tracking.forCustomer(id, ActorIdentity.from(token));
        return ResponseEntity.ok().header("Cache-Control", "no-store").header("X-Accel-Buffering", "no")
                .body(streams.open(snapshot));
    }
}
