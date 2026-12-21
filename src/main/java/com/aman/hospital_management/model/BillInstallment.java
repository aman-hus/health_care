package com.aman.hospital_management.model;

import jakarta.persistence.*;
import lombok.Getter;
import java.time.Instant;

@Entity
@Table(name = "bill_installments", uniqueConstraints = @UniqueConstraint(columnNames = {"bill_id", "installment_number"}))
@Getter
public class BillInstallment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "bill_id", nullable = false) private Long billId;
    @Column(name = "installment_number", nullable = false) private int installmentNumber;
    @Column(name = "amount_paise", nullable = false) private long amountPaise;
    @Column(name = "razorpay_link_id", unique = true, length = 80) private String linkId;
    @Column(name = "payment_url", length = 1000) private String paymentUrl;
    @Column(name = "razorpay_payment_id", unique = true, length = 80) private String paymentId;
    @Column(name = "paid_at") private Instant paidAt;

    protected BillInstallment() { }
    public BillInstallment(Long billId, int number, long amount) {
        this.billId = billId; this.installmentNumber = number; this.amountPaise = amount;
    }
    public void attachLink(String id, String url) { linkId = id; paymentUrl = url; }
    public void confirm(String id) { paymentId = id; paidAt = Instant.now(); }
}
