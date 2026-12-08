package com.aman.hospital_management.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDate;

public record DoctorLeaveRequest(@NotNull LocalDate date, @NotBlank String remark) { }
