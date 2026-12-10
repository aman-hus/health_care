package com.aman.hospital_management.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import com.aman.hospital_management.model.Availability;

public record DoctorAvailabilityDayResponse(
        LocalDate date,
        Availability available,
        LocalTime workingStartTime,
        LocalTime workingEndTime,
        String remark
) { }
