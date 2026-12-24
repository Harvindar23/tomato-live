package com.tomato.live.payment;

import com.tomato.live.common.ApiException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Validator;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@RestController
class PaymentController {
    private final WebhookSignature signature;
    private final ObjectMapper mapper;
    private final Validator validator;
    private final PaymentService payments;

    PaymentController(WebhookSignature signature, ObjectMapper mapper, Validator validator, PaymentService payments) {
        this.signature = signature;
        this.mapper = mapper;
        this.validator = validator;
        this.payments = payments;
    }

    @PostMapping(path = "/api/payments/webhook", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = PaymentEvent.class))))
    Receipt webhook(@RequestHeader("X-Signature") String header, @RequestBody byte[] rawBody) {
        signature.verify(header, rawBody);
        payments.accept(readEvent(rawBody));
        return new Receipt("processed");
    }

    private PaymentEvent readEvent(byte[] body) {
        PaymentEvent event;
        try {
            event = mapper.readValue(body, PaymentEvent.class);
        } catch (JacksonException error) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_EVENT", "Invalid webhook JSON.");
        }
        if (event == null || !validator.validate(event).isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_EVENT", "Provide the event ID, type, order ID and amount.");
        }
        return event;
    }

    record Receipt(String status) {
    }
}
