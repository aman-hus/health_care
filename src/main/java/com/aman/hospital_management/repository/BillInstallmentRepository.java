package com.aman.hospital_management.repository;

import com.aman.hospital_management.model.BillInstallment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface BillInstallmentRepository extends JpaRepository<BillInstallment, Long> {
    List<BillInstallment> findByBillIdOrderByInstallmentNumber(Long billId);
    Optional<BillInstallment> findByLinkId(String linkId);
    @org.springframework.data.jpa.repository.Query("""
            select p.linkId from BillInstallment p
            where p.linkId is not null and p.paymentId is null
            order by p.id
            """)
    List<String> findUnpaidLinkIds();
}
