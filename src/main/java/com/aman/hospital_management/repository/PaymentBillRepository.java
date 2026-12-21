package com.aman.hospital_management.repository;

import com.aman.hospital_management.model.PaymentBill;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;

public interface PaymentBillRepository extends JpaRepository<PaymentBill, Long> {
    List<PaymentBill> findByHospitalIdOrderByIdDesc(Long hospitalId);
    Optional<PaymentBill> findByConsultationIdAndHospitalId(Long consultationId, Long hospitalId);
    Optional<PaymentBill> findByIdAndHospitalId(Long id, Long hospitalId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from PaymentBill b where b.id = :id")
    Optional<PaymentBill> lockById(@Param("id") Long id);
}
