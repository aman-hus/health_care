package com.aman.hospital_management.service;

import com.aman.hospital_management.repository.BillInstallmentRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Checks outstanding links without requiring a webhook endpoint or secret. */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "razorpay.polling.enabled", havingValue = "true", matchIfMissing = true)
public class RazorpayPollingJob {
    private static final Logger log = LoggerFactory.getLogger(RazorpayPollingJob.class);
    private final BillInstallmentRepository installments;
    private final BillingService billing;
    private final RazorpayGateway gateway;

    @Scheduled(fixedDelayString = "${razorpay.polling.delay-ms:60000}",
            initialDelayString = "${razorpay.polling.initial-delay-ms:15000}")
    public void poll() {
        if (!gateway.hasCredentials()) return;
        var links = installments.findUnpaidLinkIds();
        int failures = 0;
        for (String linkId : links) {
            try {
                // Each call runs in its own transaction and verifies the captured payment.
                billing.reconcileLink(linkId);
            } catch (RuntimeException ex) {
                failures++;
            }
        }
        if (failures > 0)
            log.warn("Razorpay polling failed for {} of {} links; will retry on the next cycle.",
                    failures, links.size());
    }
}
