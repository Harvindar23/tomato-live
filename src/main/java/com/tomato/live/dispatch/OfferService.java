package com.tomato.live.dispatch;

import com.tomato.live.common.ApiException;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class OfferService {
    private final OfferRepository offers;
    private final DispatchRepository dispatch;

    OfferService(OfferRepository offers, DispatchRepository dispatch) {
        this.offers = offers;
        this.dispatch = dispatch;
    }

    List<OfferResponse> activeOffers(UUID rider) {
        return offers.activeOffers(rider);
    }

    @Transactional
    public OfferResponse accept(UUID rider, UUID offer) {
        UUID order = offers.orderForOffer(offer, rider).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "OFFER_NOT_FOUND", "Offer does not exist for this rider."));
        if (!dispatch.lockOrder(order).awaitingAssignment() || !offers.accept(offer)) {
            throw new ApiException(HttpStatus.CONFLICT, "OFFER_UNAVAILABLE", "This offer is no longer available.");
        }
        dispatch.assign(order, rider);
        return new OfferResponse(offer, order);
    }
}
