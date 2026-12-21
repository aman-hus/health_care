package com.aman.hospital_management.repository;

import com.aman.hospital_management.model.Consultation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.List;

public interface ConsultationRepository extends JpaRepository<Consultation, Long> {
    @org.springframework.data.jpa.repository.Query("""
            select c from Consultation c
            where c.hospital.id = :hospitalId
              and c.status = com.aman.hospital_management.model.ConsultationStatus.COMPLETED
              and not exists (select b.id from PaymentBill b where b.consultationId = c.id)
            order by c.id
            """)
    List<Consultation> findCompletedWithoutBill(@org.springframework.data.repository.query.Param("hospitalId") Long hospitalId);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select c from Consultation c where c.id = :id and c.hospital.id = :hospitalId")
    Optional<Consultation> lockForBilling(@org.springframework.data.repository.query.Param("id") Long id,
                                         @org.springframework.data.repository.query.Param("hospitalId") Long hospitalId);
    Optional<Consultation> findByIdAndHospital_Id(Long id, Long hospitalId);
    Optional<Consultation> findByAppointment_IdAndHospital_Id(Long appointmentId, Long hospitalId);
    boolean existsByAppointment_IdAndHospital_Id(Long appointmentId, Long hospitalId);
}
