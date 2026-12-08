package com.aman.hospital_management.dto;

import com.aman.hospital_management.model.Availability;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalTime;

public record DoctorAvailabilityRequest(@NotNull LocalDate date, @NotNull Availability available,
                                       LocalTime workingStartTime, LocalTime workingEndTime) { }
