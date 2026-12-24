package com.tomato.live.payment;

import com.tomato.live.common.ApiException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
class WebhookSignature {
    private static final long TOLERANCE_SECONDS = 300;
    private static final Pattern HEADER = Pattern.compile("t=([0-9]{1,12}),v1=([0-9a-fA-F]{64})");
    private final String secret;

    WebhookSignature(@Value("${TOMATO_PAYMENT_WEBHOOK_SECRET:}") String secret) {
        this.secret = secret;
    }

    void verify(String header, byte[] body) {
        if (secret.isBlank()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PAYMENT_UNAVAILABLE", "Webhook is not configured.");
        }
        var signature = HEADER.matcher(header);
        if (!signature.matches()) {
            throw unauthorized();
        }

        String timestamp = signature.group(1);
        long sentAt = Long.parseLong(timestamp);
        long now = Instant.now().getEpochSecond();
        if (Math.abs(now - sentAt) > TOLERANCE_SECONDS
                || !MessageDigest.isEqual(sign(timestamp, body), HexFormat.of().parseHex(signature.group(2)))) {
            throw unauthorized();
        }
    }

    private byte[] sign(String timestamp, byte[] body) {
        try {
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            mac.update((timestamp + ".").getBytes(StandardCharsets.US_ASCII));
            return mac.doFinal(body);
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException("Could not initialize webhook signature verification.", error);
        }
    }

    private ApiException unauthorized() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_SIGNATURE", "Invalid or expired webhook signature.");
    }
}
