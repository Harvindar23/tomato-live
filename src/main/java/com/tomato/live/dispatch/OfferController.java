package com.tomato.live.dispatch;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/riders/{id}/offers")
@SecurityRequirement(name = "bearerAuth")
class OfferController {
    private final OfferService offers;

    OfferController(OfferService offers) {
        this.offers = offers;
    }

    @GetMapping
    Offers list(@PathVariable UUID id) {
        return new Offers(offers.activeOffers(id));
    }

    @PostMapping("/{offerId}/accept")
    OfferResponse accept(@PathVariable UUID id, @PathVariable UUID offerId) {
        return offers.accept(id, offerId);
    }

    record Offers(List<OfferResponse> offers) {
    }
}
