package com.aman.hospital_management.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

@Service
public class RazorpayGateway {
    private final RestClient client;
    private final String keyId;
    private final String keySecret;
    private final String webhookSecret;
    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {};

    public RazorpayGateway(@Value("${razorpay.key-id:}") String keyId,
                           @Value("${razorpay.key-secret:}") String keySecret,
                           @Value("${razorpay.webhook-secret:}") String webhookSecret) {
        this.keyId = keyId;
        this.keySecret = keySecret;
        this.webhookSecret = webhookSecret;
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(java.time.Duration.ofSeconds(10));
        factory.setReadTimeout(java.time.Duration.ofSeconds(20));
        this.client = RestClient.builder().requestFactory(factory).baseUrl("https://api.razorpay.com/v1").build();
    }

    private void requireKeys() {
        if (keyId.isBlank() || keySecret.isBlank())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Razorpay credentials are not configured.");
    }

    public boolean hasCredentials() { return !keyId.isBlank() && !keySecret.isBlank(); }

    public Map<String, Object> createLink(long paise, String reference) {
        requireKeys();
        // Recover a link if a previous creation succeeded but its response or DB commit was lost.
        Map<String, Object> existing = get("/payment_links?reference_id={id}", reference);
        if (existing.get("payment_links") instanceof List<?> links && !links.isEmpty()) {
            if (links.size() != 1 || !(links.get(0) instanceof Map<?, ?> found)
                    || !reference.equals(found.get("reference_id"))
                    || !(found.get("amount") instanceof Number amount) || amount.longValue() != paise
                    || !"INR".equals(found.get("currency")))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Existing Razorpay link does not match.");
            @SuppressWarnings("unchecked") Map<String, Object> recovered = (Map<String, Object>) found;
            return recovered;
        }
        try {
            return client.post().uri("/payment_links")
                    .headers(h -> h.setBasicAuth(keyId, keySecret))
                    .body(Map.of("amount", paise, "currency", "INR", "accept_partial", false,
                            "reference_id", reference, "description", "Hospital bill " + reference,
                            "notify", Map.of("sms", false, "email", false)))
                    .retrieve().body(MAP);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Razorpay could not create the payment link.");
        }
    }

    public Map<String, Object> fetchLink(String id) { return get("/payment_links/{id}", id); }
    public Map<String, Object> fetchPayment(String id) { return get("/payments/{id}", id); }
    public Map<String, Object> fetchOrderPayments(String id) { return get("/orders/{id}/payments", id); }

    private Map<String, Object> get(String path, String id) {
        requireKeys();
        try {
            return client.get().uri(path, id).headers(h -> h.setBasicAuth(keyId, keySecret))
                    .retrieve().body(MAP);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Razorpay lookup failed.");
        }
    }

    public void verifyWebhook(byte[] body, String signature) {
        if (webhookSecret.isBlank())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Webhook secret is not configured.");
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = mac.doFinal(body);
            byte[] supplied = signature == null ? new byte[0] : HexFormat.of().parseHex(signature);
            if (!MessageDigest.isEqual(expected, supplied)) throw new IllegalArgumentException();
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid webhook signature.");
        } catch (java.security.GeneralSecurityException ex) {
            throw new IllegalStateException("Cannot verify webhook signature.", ex);
        }
    }
}
