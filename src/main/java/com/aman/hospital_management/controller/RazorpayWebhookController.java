package com.aman.hospital_management.controller;

import com.aman.hospital_management.service.BillingService;
import com.aman.hospital_management.service.RazorpayGateway;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class RazorpayWebhookController {
    private final RazorpayGateway gateway;
    private final BillingService billing;
    private final ObjectMapper mapper;

    @PostMapping("/api/payments/razorpay/webhook")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void receive(@RequestBody byte[] body,
                        @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature) {
        gateway.verifyWebhook(body, signature);
        Map<?, ?> event;
        try {
            event = mapper.readValue(body, Map.class);
        } catch (RuntimeException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid webhook payload.");
        }
        if (!"payment_link.paid".equals(event.get("event"))) return;
        if (event.get("payload") instanceof Map<?, ?> payload &&
                payload.get("payment_link") instanceof Map<?, ?> link &&
                link.get("entity") instanceof Map<?, ?> entity &&
                entity.get("id") instanceof String id) {
            billing.reconcileLink(id);
            return;
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing payment link.");
    }
}
