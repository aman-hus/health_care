package com.aman.hospital_management.controller;

import com.aman.hospital_management.dto.DoctorAvailabilityPageResponse;
import com.aman.hospital_management.dto.DoctorAvailabilityRequest;
import com.aman.hospital_management.dto.DoctorDateAvailabilityResponse;
import com.aman.hospital_management.dto.DoctorLeaveRequest;
import com.aman.hospital_management.dto.DoctorLeaveRequestResponse;
import com.aman.hospital_management.dto.AvailableDoctorResponse;
import com.aman.hospital_management.service.AppointmentService;
import com.aman.hospital_management.service.UserDirectoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.List;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/admin/doctors")
@RequiredArgsConstructor
public class AdminDoctorController {
    private final UserDirectoryService userDirectoryService;
    private final AppointmentService appointmentService;

    @GetMapping("/available")
    public List<AvailableDoctorResponse> getAvailableDoctors(@RequestParam LocalDate date) {
        return appointmentService.findAvailableDoctors(date);
    }

    @GetMapping("/{doctorId}/availability")
    public DoctorAvailabilityPageResponse getAvailability(@PathVariable Long doctorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "page must be 0 or greater and size must be between 1 and 100.");
        }
        return userDirectoryService.getDoctorAvailability(doctorId,
                PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "date")));
    }

    @GetMapping("/{doctorId}/availability/{date}")
    public com.aman.hospital_management.dto.DoctorAvailabilityDayResponse getAvailabilityForDate(
            @PathVariable Long doctorId, @PathVariable java.time.LocalDate date) {
        return userDirectoryService.getDoctorAvailabilityForDate(doctorId, date);
    }

    @PutMapping("/{doctorId}/availability")
    public DoctorDateAvailabilityResponse updateAvailability(@PathVariable Long doctorId,
            @Valid @RequestBody DoctorAvailabilityRequest request) {
        return userDirectoryService.updateDoctorAvailabilityAsAdmin(doctorId, request);
    }

    @PostMapping("/{doctorId}/leave")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> applyLeave(@PathVariable Long doctorId,
            @Valid @RequestBody DoctorLeaveRequest request) {
        return userDirectoryService.applyDoctorLeave(doctorId, request.date(), request.remark());
    }

    @PostMapping("/{doctorId}/leave/{date}/approve")
    public Map<String, Object> approveLeave(@PathVariable Long doctorId, @PathVariable LocalDate date) {
        return userDirectoryService.decideDoctorLeave(doctorId, date, true);
    }

    @GetMapping("/leave/pending")
    public List<DoctorLeaveRequestResponse> getPendingLeaves() {
        return userDirectoryService.getPendingDoctorLeaves();
    }

    @PostMapping("/{doctorId}/leave/{date}/reject")
    public Map<String, Object> rejectLeave(@PathVariable Long doctorId, @PathVariable LocalDate date) {
        return userDirectoryService.decideDoctorLeave(doctorId, date, false);
    }

    @GetMapping("/leave/approved")
    public List<DoctorLeaveRequestResponse> getApprovedLeaves() {
        return userDirectoryService.getApprovedDoctorLeaves();
    }

    @GetMapping("/leave/rejected")
    public List<DoctorLeaveRequestResponse> getRejectedLeaves() {
        return userDirectoryService.getRejectedDoctorLeaves();
    }

}
