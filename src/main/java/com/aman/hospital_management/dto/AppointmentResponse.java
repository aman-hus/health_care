package com.aman.hospital_management.dto;

import com.aman.hospital_management.model.Appointment;
import com.aman.hospital_management.model.AppointmentStatus;

import java.time.LocalDateTime;

public record AppointmentResponse(
        Long id,
        Long patientId,
        String patientName,
        Long doctorId,
        String doctorName,
        Long nurseId,
        String nurseName,
        LocalDateTime appointmentAt,
        AppointmentStatus status,
        String reason,
        String remark,
        LocalDateTime createdAt
) {
    public static AppointmentResponse from(Appointment appointment) {
        return new AppointmentResponse(
                appointment.getId(), appointment.getPatient().getId(), appointment.getPatient().getName(),
                appointment.getDoctor().getId(), appointment.getDoctor().getName(),
                appointment.getNurse() == null ? null : appointment.getNurse().getId(),
                appointment.getNurse() == null ? null : appointment.getNurse().getName(),
                appointment.getAppointmentAt(), appointment.getStatus(), appointment.getReason(),
                appointment.getActionRemark(), appointment.getCreatedAt()
        );
    }
}
