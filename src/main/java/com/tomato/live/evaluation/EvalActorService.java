package com.tomato.live.evaluation;

import com.tomato.live.auth.ActorRepository;
import com.tomato.live.auth.ActorRole;
import com.tomato.live.auth.JwtTokens;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(name = "tomato.eval.enabled", havingValue = "true")
class EvalActorService {
    private final ActorRepository actors;
    private final JwtTokens tokens;

    EvalActorService(ActorRepository actors, JwtTokens tokens) {
        this.actors = actors;
        this.tokens = tokens;
    }

    @Transactional
    public EvalActorsResponse create(EvalActorsRequest request) {
        var riders = IntStream.range(0, request.riders())
                .mapToObj(index -> createRider(request.near(), request.riderCapacity()))
                .toList();
        var restaurants = IntStream.range(0, request.restaurants())
                .mapToObj(index -> createActor(ActorRole.RESTAURANT, request.near(), null))
                .toList();
        var customers = IntStream.range(0, request.customers())
                .mapToObj(index -> createActor(ActorRole.CUSTOMER, null, null))
                .toList();
        return new EvalActorsResponse(riders, restaurants, customers);
    }

    private EvalActorsResponse.Rider createRider(EvalActorsRequest.Location near, int capacity) {
        var actor = createActor(ActorRole.RIDER, near, capacity);
        return new EvalActorsResponse.Rider(actor.id(), actor.token(), capacity);
    }

    private EvalActorsResponse.Actor createActor(ActorRole role, EvalActorsRequest.Location near, Integer capacity) {
        UUID id = UUID.randomUUID();
        actors.insert(id, role, capacity, near == null ? null : near.lat(), near == null ? null : near.lng());
        return new EvalActorsResponse.Actor(id, tokens.issue(id, role));
    }
}
