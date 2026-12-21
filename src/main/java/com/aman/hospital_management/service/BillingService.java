package com.aman.hospital_management.service;

import com.aman.hospital_management.model.*;
import com.aman.hospital_management.repository.*;
import com.aman.hospital_management.security.HospitalContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.*;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class BillingService {
    private final PaymentBillRepository bills;
    private final BillInstallmentRepository installments;
    private final ConsultationRepository consultations;
    private final UserRepository users;
    private final RazorpayGateway gateway;
    private final jakarta.persistence.EntityManager entityManager;

    public record InstallmentView(int number, long amountPaise, String linkId, String paymentUrl,
                                  String paymentId, Instant paidAt) {}
    public record BillView(Long id, String billNumber, Long consultationId, Long patientId, String patientName,
                           Long doctorId, String doctorName, long totalPaise, long paidPaise,
                           long balancePaise, int installmentCount, String status, Instant createdAt,
                           List<InstallmentView> installments) {}

    @Transactional
    public BillView createBill(Long consultationId) {
        Long hospital = HospitalContext.requireHospitalId();
        Consultation c = consultations.lockForBilling(consultationId, hospital)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Consultation not found."));
        var existing = bills.findByConsultationIdAndHospitalId(consultationId, hospital);
        if (existing.isPresent()) return view(existing.get());
        if (c.getStatus() != ConsultationStatus.COMPLETED || c.getFeesData() == null)
            throw error(HttpStatus.CONFLICT, "A completed consultation with fees is required.");
        Object previousStatus = c.getFeesData().get("paymentStatus");
        if (previousStatus != null && !"PENDING".equalsIgnoreCase(previousStatus.toString()))
            throw error(HttpStatus.CONFLICT, "Consultation already has a billing status that needs review.");
        Object total = c.getFeesData().get("totalAmount");
        long paise;
        try {
            if (total == null) throw new ArithmeticException();
            paise = new BigDecimal(total.toString()).movePointRight(2).longValueExact();
        } catch (RuntimeException ex) {
            throw error(HttpStatus.CONFLICT, "Consultation total is invalid.");
        }
        if (paise <= 0) throw error(HttpStatus.CONFLICT, "Bill total must be positive.");
        return view(bills.save(new PaymentBill(hospital, c.getId(), c.getPatient().getId(),
                c.getDoctor().getId(), paise)));
    }

    /** Creates a bill for an eligible completed consultation in the current transaction. */
    @Transactional
    public void ensureBillForCompleted(Consultation consultation) {
        if (consultation.getStatus() != ConsultationStatus.COMPLETED || consultation.getFeesData() == null) return;
        var fees = consultation.getFeesData();
        Object status = fees.get("paymentStatus");
        if (status != null && !"PENDING".equalsIgnoreCase(status.toString())) return;
        Object total = fees.get("totalAmount");
        try {
            if (total == null || new BigDecimal(total.toString()).movePointRight(2).longValueExact() <= 0) return;
        } catch (RuntimeException ex) {
            return;
        }
        createBill(consultation.getId());
    }

    @Transactional
    public List<BillView> list() {
        Long hospital = HospitalContext.requireHospitalId();
        // Include eligible consultations completed before automatic billing was introduced.
        for (Consultation consultation : consultations.findCompletedWithoutBill(hospital)) {
            ensureBillForCompleted(consultation);
        }
        return bills.findByHospitalIdOrderByIdDesc(hospital)
                .stream().map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public BillView get(Long id) { return view(find(id)); }

    @Transactional
    public BillView plan(Long id, int count) {
        PaymentBill bill = lock(id);
        if (count != 1 && count != 3) throw error(HttpStatus.BAD_REQUEST, "Choose 1 or 3 installments.");
        if (bill.getPlanCount() != 0) {
            if (bill.getPlanCount() != count) throw error(HttpStatus.CONFLICT, "A payment plan already exists.");
            return view(bill);
        }
        if (bill.getTotalPaise() < count) throw error(HttpStatus.BAD_REQUEST, "Bill is too small for this plan.");
        bill.choosePlan(count);
        long base = bill.getTotalPaise() / count;
        for (int i = 1; i <= count; i++) {
            long amount = i == count ? bill.getTotalPaise() - base * (count - 1) : base;
            installments.save(new BillInstallment(id, i, amount));
        }
        return view(bill);
    }

    @Transactional
    public BillView createLink(Long id, int number) {
        PaymentBill bill = lock(id);
        var parts = installments.findByBillIdOrderByInstallmentNumber(id);
        BillInstallment part = parts.stream().filter(p -> p.getInstallmentNumber() == number)
                .findFirst().orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Installment not found."));
        if (part.getPaymentId() != null) throw error(HttpStatus.CONFLICT, "Installment is already paid.");
        if (part.getLinkId() != null) return view(bill);
        if (parts.stream().anyMatch(p -> p.getInstallmentNumber() < number && p.getPaymentId() == null))
            throw error(HttpStatus.CONFLICT, "Pay earlier installments first.");
        Map<String, Object> link = gateway.createLink(part.getAmountPaise(), "hospital-inst-" + part.getId());
        String linkId = string(link, "id");
        String url = string(link, "short_url");
        part.attachLink(linkId, url);
        return view(bill);
    }

    // Used by signed webhooks and by the admin reconciliation endpoint.
    @Transactional
    public void reconcileLink(String linkId) {
        BillInstallment initial = installments.findByLinkId(linkId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Payment link not found."));
        Map<String, Object> link = gateway.fetchLink(linkId);
        if (!"paid".equals(link.get("status"))) return;
        bills.lockById(initial.getBillId()).orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Bill not found."));
        // Refresh after acquiring the bill lock in case another delivery was processed.
        BillInstallment part = installments.findById(initial.getId()).orElseThrow();
        entityManager.refresh(part);
        if (part.getPaymentId() != null) return;
        if (number(link, "amount") != part.getAmountPaise() ||
                number(link, "amount_paid") != part.getAmountPaise() || !"INR".equals(link.get("currency")))
            throw error(HttpStatus.CONFLICT, "Payment link amount does not match the installment.");
        String orderId = string(link, "order_id");
        Map<String, Object> orderPayments = gateway.fetchOrderPayments(orderId);
        if (!(orderPayments.get("items") instanceof List<?> payments))
            throw error(HttpStatus.BAD_GATEWAY, "Captured payment details are not available.");
        var captured = payments.stream().filter(p -> p instanceof Map<?, ?> m && "captured".equals(m.get("status"))).toList();
        if (captured.size() != 1 || !(captured.get(0) instanceof Map<?, ?> payment)
                || !(payment.get("id") instanceof String paymentId) || !orderId.equals(payment.get("order_id"))
                || !(payment.get("amount") instanceof Number amount) || amount.longValue() != part.getAmountPaise()
                || !"INR".equals(payment.get("currency")))
            throw error(HttpStatus.CONFLICT, "Payment has not been captured for the expected amount.");
        part.confirm(paymentId);
    }

    @Transactional
    public BillView reconcileBill(Long id) {
        PaymentBill bill = lock(id);
        for (var part : installments.findByBillIdOrderByInstallmentNumber(id)) {
            if (part.getLinkId() != null && part.getPaymentId() == null) reconcileLink(part.getLinkId());
        }
        return view(bill);
    }

    private PaymentBill find(Long id) {
        return bills.findByIdAndHospitalId(id, HospitalContext.requireHospitalId())
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Bill not found."));
    }
    private PaymentBill lock(Long id) {
        find(id);
        PaymentBill bill = bills.lockById(id).orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Bill not found."));
        entityManager.refresh(bill);
        return bill;
    }
    private BillView view(PaymentBill bill) {
        var parts = installments.findByBillIdOrderByInstallmentNumber(bill.getId());
        long paid = parts.stream().filter(p -> p.getPaymentId() != null).mapToLong(BillInstallment::getAmountPaise).sum();
        long balance = bill.getTotalPaise() - paid;
        String status = balance == 0 ? "PAID" : paid > 0 ? "PARTIALLY_PAID" : "PENDING";
        return new BillView(bill.getId(), "BILL-" + bill.getId(), bill.getConsultationId(), bill.getPatientId(),
                users.findById(bill.getPatientId()).map(AppUser::getName).orElse(""),
                bill.getDoctorId(), users.findById(bill.getDoctorId()).map(AppUser::getName).orElse(""),
                bill.getTotalPaise(), paid, balance, bill.getPlanCount(), status, bill.getCreatedAt(),
                parts.stream().map(p -> new InstallmentView(p.getInstallmentNumber(), p.getAmountPaise(),
                        p.getLinkId(), p.getPaymentUrl(), p.getPaymentId(), p.getPaidAt())).toList());
    }
    private static String string(Map<String, Object> map, String key) {
        if (map != null && map.get(key) instanceof String s && !s.isBlank()) return s;
        throw error(HttpStatus.BAD_GATEWAY, "Incomplete Razorpay response.");
    }
    private static long number(Map<String, Object> map, String key) {
        if (map != null && map.get(key) instanceof Number n) return n.longValue();
        throw error(HttpStatus.BAD_GATEWAY, "Incomplete Razorpay response.");
    }
    private static ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }
}
