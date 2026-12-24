package com.tomato.live.evaluation;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

record EvalActorsRequest(
        @Min(0) @Max(500) int riders,
        @Min(0) @Max(500) int restaurants,
        @Min(0) @Max(500) int customers,
        @NotNull @Valid Location near,
        @JsonProperty("rider_capacity") @Min(1) @Max(100) int riderCapacity) {

    record Location(
            @NotNull @DecimalMin("-90") @DecimalMax("90") Double lat,
            @NotNull @DecimalMin("-180") @DecimalMax("180") Double lng) {
    }
}
