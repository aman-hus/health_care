package com.aman.hospital_management.controller;

import com.aman.hospital_management.dto.UserDirectoryResponse;
import com.aman.hospital_management.dto.MyProfileResponse;
import com.aman.hospital_management.dto.DoctorAvailabilityRequest;
import com.aman.hospital_management.dto.DoctorDateAvailabilityResponse;
import com.aman.hospital_management.dto.DoctorAvailabilityScheduleRequest;
import com.aman.hospital_management.dto.DoctorAvailabilityPageResponse;
import com.aman.hospital_management.dto.DoctorLeaveRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import com.aman.hospital_management.service.UserDirectoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;

import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserDirectoryService userDirectoryService;

    @GetMapping("/me")
    public MyProfileResponse getMyProfile(Authentication authentication) {
        return userDirectoryService.getMyProfile(authentication.getName());
    }

    @PatchMapping("/me/availability")
    @ResponseStatus(HttpStatus.OK)
    public DoctorDateAvailabilityResponse updateMyAvailability(Authentication authentication,
            @Valid @RequestBody DoctorAvailabilityRequest request) {
        return userDirectoryService.updateDoctorAvailabilityRequest(authentication.getName(), request.date(), request.available(),
                request.workingStartTime(), request.workingEndTime());
    }

    @PostMapping("/me/leave")
    @ResponseStatus(HttpStatus.CREATED)
    public java.util.Map<String, Object> applyMyLeave(Authentication authentication,
            @Valid @RequestBody DoctorLeaveRequest request) {
        return userDirectoryService.applyMyDoctorLeave(authentication.getName(), request.date(), request.remark());
    }

    @GetMapping("/me/availability")
    public DoctorAvailabilityPageResponse getMyAvailability(Authentication authentication,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "0") int page,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "20") int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "page must be 0 or greater and size must be between 1 and 100.");
        }
        return userDirectoryService.getMyAvailability(authentication.getName(),
                PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "date")));
    }

    @GetMapping("/me/availability/pending")
    public DoctorAvailabilityPageResponse getMyAvailabilityPending(
            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "page must be 0 or greater and size must be between 1 and 100.");
        }

        return userDirectoryService.getMyAvailabilityPending(
                authentication.getName(),
                PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "date")));
    }

    @GetMapping("/me/availability/approved")
    public DoctorAvailabilityPageResponse getMyAvailabilityApproved(
            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "page must be 0 or greater and size must be between 1 and 100.");
        }

        return userDirectoryService.getMyAvailabilityApproved(
                authentication.getName(),
                PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "date")));
    }

    @GetMapping("/me/availability/rejected")
    public DoctorAvailabilityPageResponse getMyAvailabilityRejected(
            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "page must be 0 or greater and size must be between 1 and 100.");
        }

        return userDirectoryService.getMyAvailabilityRejected(
                authentication.getName(),
                PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "date")));
    }

    @PutMapping("/me/availability/schedule")
    public java.util.Map<String, Object> setMyAvailabilitySchedule(Authentication authentication,
            @Valid @RequestBody DoctorAvailabilityScheduleRequest request) {
        return userDirectoryService.setDoctorAvailabilitySchedule(authentication.getName(), request);
    }

    @GetMapping
    public List<UserDirectoryResponse> getAllUsers() {
        return userDirectoryService.getAllUsers();
    }

    @GetMapping("/{id}")
    public UserDirectoryResponse getUserById(@PathVariable Long id) {
        return userDirectoryService.getUserById(id);
    }
}
