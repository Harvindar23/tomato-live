package com.tomato.live.rider;

import com.tomato.live.auth.ActorRepository;
import com.tomato.live.auth.ActorRole;
import com.tomato.live.common.ApiException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
class RiderLocationService {
    private final RiderLocationRepository locations;
    private final ActorRepository actors;

    RiderLocationService(RiderLocationRepository locations, ActorRepository actors) {
        this.locations = locations;
        this.actors = actors;
    }

    void ping(UUID riderId, RiderLocationRequest request) {
        if (!locations.record(riderId, request) && !actors.exists(riderId, ActorRole.RIDER)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "This rider is not registered.");
        }
    }
}
