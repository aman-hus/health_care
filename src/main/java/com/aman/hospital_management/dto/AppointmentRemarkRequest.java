package com.aman.hospital_management.dto;

import jakarta.validation.constraints.NotBlank;

public record AppointmentRemarkRequest(@NotBlank String remark) { }
