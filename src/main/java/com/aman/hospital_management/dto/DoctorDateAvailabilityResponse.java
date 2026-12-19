package com.aman.hospital_management.dto;

import com.aman.hospital_management.model.Availability;

import java.time.LocalDate;

public record DoctorDateAvailabilityResponse(Long doctorId, LocalDate date, Availability available, String message) { }
