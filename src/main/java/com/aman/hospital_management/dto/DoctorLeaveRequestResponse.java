package com.aman.hospital_management.dto;

import com.aman.hospital_management.model.Availability;
import java.time.LocalDate;

public record DoctorLeaveRequestResponse(Long doctorId, String doctorName, LocalDate date,
                                         Availability available, String remark) { }
