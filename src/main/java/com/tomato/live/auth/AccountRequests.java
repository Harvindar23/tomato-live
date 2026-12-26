package com.tomato.live.auth;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

final class AccountRequests {
    private AccountRequests() {
    }

    record Destination(@NotNull @DecimalMin("-90") @DecimalMax("90") Double lat,
                       @NotNull @DecimalMin("-180") @DecimalMax("180") Double lng) {}

    record Login(@NotBlank @Size(max = 64) String username,
                 @NotBlank @Size(max = 72) String password) {
    }

    record Registration(@NotBlank @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9._-]{2,63}") String username,
                        @NotBlank @Size(max = 100) String name,
                        @NotBlank @Size(min = 12, max = 72) String password) {
    }

    record Staff(@NotBlank @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9._-]{2,63}") String username,
                 @NotBlank @Size(max = 100) String name,
                 @NotBlank @Size(min = 12, max = 72) String password,
                 @NotNull ActorRole role,
                 @Min(1) @Max(20) Integer capacity,
                 @DecimalMin("-90") @DecimalMax("90") Double lat,
                 @DecimalMin("-180") @DecimalMax("180") Double lng) {
    }
}
