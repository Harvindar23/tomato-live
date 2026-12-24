package com.tomato.live.evaluation;

import java.util.List;
import java.util.UUID;

record EvalActorsResponse(List<Rider> riders, List<Actor> restaurants, List<Actor> customers) {
    record Rider(UUID id, String token, int capacity) {
    }

    record Actor(UUID id, String token) {
    }
}
