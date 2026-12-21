package com.aman.hospital_management.model;

import jakarta.persistence.*;
import lombok.Getter;
import java.time.Instant;

@Entity
@Table(name = "payment_bills")
@Getter
public class PaymentBill {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "hospital_id", nullable = false) private Long hospitalId;
    @Column(name = "consultation_id", nullable = false, unique = true) private Long consultationId;
    @Column(name = "patient_id", nullable = false) private Long patientId;
    @Column(name = "doctor_id", nullable = false) private Long doctorId;
    @Column(name = "total_paise", nullable = false) private long totalPaise;
    @Column(name = "plan_count", nullable = false) private int planCount;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected PaymentBill() { }
    public PaymentBill(Long hospitalId, Long consultationId, Long patientId, Long doctorId, long totalPaise) {
        this.hospitalId = hospitalId;
        this.consultationId = consultationId;
        this.patientId = patientId;
        this.doctorId = doctorId;
        this.totalPaise = totalPaise;
        this.createdAt = Instant.now();
    }
    public void choosePlan(int count) { this.planCount = count; }
}
