package com.tomato.live.support;

import com.fasterxml.jackson.annotation.JsonProperty;

record SupportAnswer(String answer, String status, @JsonProperty("eta_seconds") Long etaSeconds,
                     @JsonProperty("delay_reason") DelayReason delayReason, String tool, String mode) {
}
