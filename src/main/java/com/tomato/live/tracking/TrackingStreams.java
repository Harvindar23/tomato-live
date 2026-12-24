package com.tomato.live.tracking;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Component
class TrackingStreams {
    private static final Duration TIMEOUT = Duration.ofMinutes(20);
    private static final Duration HEARTBEAT = Duration.ofSeconds(15);
    private final TrackingService tracking;
    private final Map<SseEmitter, Subscription> streams = new ConcurrentHashMap<>();

    TrackingStreams(TrackingService tracking) {
        this.tracking = tracking;
    }

    SseEmitter open(TrackingSnapshot initial) {
        var emitter = new SseEmitter(TIMEOUT.toMillis());
        emitter.onCompletion(() -> streams.remove(emitter));
        emitter.onTimeout(emitter::complete);
        emitter.onError(error -> streams.remove(emitter));
        if (!send(emitter, snapshotEvent(initial))) {
            return emitter;
        }
        if (terminal(initial)) {
            emitter.complete();
        } else {
            streams.put(emitter, new Subscription(initial, Instant.now()));
        }
        return emitter;
    }

    @Scheduled(fixedDelay = 1000)
    void publishChanges() {
        var ids = new HashSet<UUID>();
        streams.values().forEach(subscription -> ids.add(subscription.snapshot().orderId()));
        if (ids.isEmpty()) {
            return;
        }

        var snapshots = tracking.snapshots(ids);
        Instant now = Instant.now();
        streams.forEach((emitter, subscription) -> {
            var snapshot = snapshots.get(subscription.snapshot().orderId());
            if (snapshot != null) {
                publish(emitter, subscription, snapshot, now);
            }
        });
    }

    private void publish(SseEmitter emitter, Subscription previous, TrackingSnapshot snapshot, Instant now) {
        if (!snapshot.equals(previous.snapshot())) {
            update(emitter, previous, snapshot, now, snapshotEvent(snapshot));
        } else if (!now.isBefore(previous.lastSent().plus(HEARTBEAT))) {
            update(emitter, previous, snapshot, now, SseEmitter.event().comment("heartbeat"));
        }
    }

    private void update(SseEmitter emitter, Subscription previous, TrackingSnapshot snapshot,
                        Instant now, SseEmitter.SseEventBuilder event) {
        if (!send(emitter, event)) {
            return;
        }
        if (terminal(snapshot)) {
            streams.remove(emitter);
            emitter.complete();
        } else {
            streams.replace(emitter, previous, new Subscription(snapshot, now));
        }
    }

    private boolean terminal(TrackingSnapshot snapshot) {
        return "DELIVERED".equals(snapshot.status()) || "CANCELLED".equals(snapshot.status());
    }

    private SseEmitter.SseEventBuilder snapshotEvent(TrackingSnapshot snapshot) {
        return SseEmitter.event().name("tracking").data(snapshot, MediaType.APPLICATION_JSON);
    }

    private boolean send(SseEmitter emitter, SseEmitter.SseEventBuilder event) {
        try {
            emitter.send(event);
            return true;
        } catch (IOException | IllegalStateException error) {
            streams.remove(emitter);
            emitter.completeWithError(error);
            return false;
        }
    }

    private record Subscription(TrackingSnapshot snapshot, Instant lastSent) {
    }
}
