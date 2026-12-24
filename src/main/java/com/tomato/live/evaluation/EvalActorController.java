package com.tomato.live.evaluation;

import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ConditionalOnProperty(name = "tomato.eval.enabled", havingValue = "true")
class EvalActorController {
    private final EvalActorService service;

    EvalActorController(EvalActorService service) {
        this.service = service;
    }

    @PostMapping("/api/eval/actors")
    EvalActorsResponse create(@Valid @RequestBody EvalActorsRequest request) {
        return service.create(request);
    }
}
