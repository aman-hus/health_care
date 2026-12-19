package com.aman.hospital_management.service;

import com.aman.hospital_management.dto.UserDirectoryResponse;
import com.aman.hospital_management.model.Availability;
import com.aman.hospital_management.model.Role;
import com.aman.hospital_management.repository.HospitalMembershipRepository;
import com.aman.hospital_management.repository.UserRepository;
import com.aman.hospital_management.repository.DoctorAvailabilityRepository;
import com.aman.hospital_management.repository.HospitalRepository;
import com.aman.hospital_management.model.DoctorAvailability;
import com.aman.hospital_management.dto.MyProfileResponse;
import com.aman.hospital_management.dto.DoctorAvailabilityRequest;
import com.aman.hospital_management.dto.DoctorDateAvailabilityResponse;
import com.aman.hospital_management.dto.DoctorAvailabilityScheduleRequest;
import com.aman.hospital_management.dto.DoctorAvailabilityPageResponse;
import com.aman.hospital_management.dto.DoctorAvailabilityDayResponse;
import com.aman.hospital_management.dto.DoctorLeaveRequestResponse;
import com.aman.hospital_management.security.HospitalContext;
import com.aman.hospital_management.util.UserUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Pageable;

@Service
@RequiredArgsConstructor
public class UserDirectoryService {

    private final HospitalMembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final DoctorAvailabilityRepository doctorAvailabilityRepository;
    private final HospitalRepository hospitalRepository;

    @Transactional(readOnly = true)
    public MyProfileResponse getMyProfile(String email) {
        var user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        return new MyProfileResponse(user.getId(), user.getName(), user.getEmail(),
                user.getProfileImageUrl(), user.getSpecialization(), user.getMrnNumber());
    }

    @Transactional
    public DoctorDateAvailabilityResponse updateDoctorAvailabilityRequest(String email, java.time.LocalDate date, Availability available,
            java.time.LocalTime workingStartTime, java.time.LocalTime workingEndTime) {
        var user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Long hospitalId = HospitalContext.requireHospitalId();
        var membership = membershipRepository.findByHospital_IdAndUser_IdAndEnabledTrue(hospitalId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found in this hospital."));
        if (membership.getRole() != com.aman.hospital_management.model.Role.DOCTOR) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only doctors can update their appointment availability.");
        }
        if (date.isBefore(java.time.LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Availability date cannot be in the past.");
        }
        if (available == Availability.PENDING) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Use the leave request endpoint to submit a pending availability request.");
        }
        if (UserUtil.isAvailable(available) && (workingStartTime == null || workingEndTime == null || !workingEndTime.isAfter(workingStartTime))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Working hours with an end time after the start time are required when marking a date available.");
        }
        var hospital = hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Hospital not found."));
        var availability = doctorAvailabilityRepository.findByHospital_IdAndDoctor_IdAndDate(
                hospitalId, user.getId(), date).orElseGet(() -> new DoctorAvailability(hospital, user, date,
                available, workingStartTime, workingEndTime));
        availability.setAvailable(available);
        if (workingStartTime != null && workingEndTime != null) availability.setWorkingHours(workingStartTime, workingEndTime);
        doctorAvailabilityRepository.save(availability);
        return new DoctorDateAvailabilityResponse(user.getId(), date, available,
                UserUtil.isAvailable(available) ? "Doctor marked available for this date." : "Doctor marked unavailable for this date.");
    }

    @Transactional(readOnly = true)
    public DoctorAvailabilityPageResponse getMyAvailability(String email, Pageable pageable) {
        var doctor = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Long hospitalId = HospitalContext.requireHospitalId();
        var membership = membershipRepository.findByHospital_IdAndUser_IdAndEnabledTrue(hospitalId, doctor.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found in this hospital."));
        if (membership.getRole() != com.aman.hospital_management.model.Role.DOCTOR) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only doctors can view their own availability.");
        }
        var result = doctorAvailabilityRepository.findByHospital_IdAndDoctor_Id(hospitalId, doctor.getId(), pageable);
        var dates = result.getContent().stream()
                .map(day -> new DoctorAvailabilityDayResponse(day.getDate(), day.getAvailable(),
                        day.getWorkingStartTime(), day.getWorkingEndTime(), day.getLeaveRemark()))
                .toList();
        return new DoctorAvailabilityPageResponse(doctor.getId(), dates, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    private DoctorAvailabilityPageResponse getMyAvailabilityByStatus(
            String email,
            Availability status,
            Pageable pageable
    ) {
        var doctor = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"));

        Long hospitalId = HospitalContext.requireHospitalId();

        var membership = membershipRepository
                .findByHospital_IdAndUser_IdAndEnabledTrue(hospitalId, doctor.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found in this hospital."));

        if (membership.getRole() != Role.DOCTOR) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only doctors can view their own availability.");
        }

        var result = doctorAvailabilityRepository
                .findByHospital_IdAndDoctor_IdAndAvailableAndLeaveRemarkIsNotNull(
                        hospitalId, doctor.getId(), status, pageable);

        var dates = result.getContent().stream()
                .map(day -> new DoctorAvailabilityDayResponse(
                        day.getDate(),
                        day.getAvailable(),
                        day.getWorkingStartTime(),
                        day.getWorkingEndTime(),
                        day.getLeaveRemark()))
                .toList();

        return new DoctorAvailabilityPageResponse(
                doctor.getId(),
                dates,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public DoctorAvailabilityPageResponse getMyAvailabilityPending(
            String email, Pageable pageable) {

        return getMyAvailabilityByStatus(email, Availability.PENDING, pageable);
    }

    @Transactional(readOnly = true)
    public DoctorAvailabilityPageResponse getMyAvailabilityApproved(
            String email, Pageable pageable) {

        return getMyAvailabilityByStatus(email, Availability.FALSE, pageable);
    }

    @Transactional(readOnly = true)
    public DoctorAvailabilityPageResponse getMyAvailabilityRejected(
            String email, Pageable pageable) {

        return getMyAvailabilityByStatus(email, Availability.TRUE, pageable);
    }

    @Transactional(readOnly = true)
    public DoctorAvailabilityPageResponse getDoctorAvailability(Long doctorId, Pageable pageable) {
        var doctor = doctorInCurrentHospital(doctorId);
        Long hospitalId = HospitalContext.requireHospitalId();
        var result = doctorAvailabilityRepository.findByHospital_IdAndDoctor_Id(hospitalId, doctor.getId(), pageable);
        var dates = result.getContent().stream()
                .map(day -> new DoctorAvailabilityDayResponse(day.getDate(), day.getAvailable(),
                        day.getWorkingStartTime(), day.getWorkingEndTime(), day.getLeaveRemark()))
                .toList();
        return new DoctorAvailabilityPageResponse(doctor.getId(), dates, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public DoctorAvailabilityDayResponse getDoctorAvailabilityForDate(Long doctorId, LocalDate date) {
        doctorInCurrentHospital(doctorId);
        if (date == null || date.isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Availability date must be today or in the future.");
        }
        var availability = doctorAvailabilityRepository.findByHospital_IdAndDoctor_IdAndDate(
                HospitalContext.requireHospitalId(), doctorId, date).orElse(null);
        return availability == null
                ? new DoctorAvailabilityDayResponse(date, Availability.FALSE, null, null, null)
                : new DoctorAvailabilityDayResponse(date, availability.getAvailable(),
                        availability.getWorkingStartTime(), availability.getWorkingEndTime(), availability.getLeaveRemark());
    }

    @Transactional
    public DoctorDateAvailabilityResponse updateDoctorAvailabilityAsAdmin(Long doctorId, DoctorAvailabilityRequest request) {
        var doctor = doctorInCurrentHospital(doctorId);
        LocalDate date = request.date();
        if (date.isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Availability date cannot be in the past.");
        }
        if (request.available() == Availability.PENDING) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Pending status is reserved for doctor leave requests.");
        }
        if (UserUtil.isAvailable(request.available()) && (request.workingStartTime() == null
                || request.workingEndTime() == null || !request.workingEndTime().isAfter(request.workingStartTime()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Valid working hours are required when marking a date available.");
        }
        Long hospitalId = HospitalContext.requireHospitalId();
        var hospital = hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Hospital not found."));
        var availability = doctorAvailabilityRepository.findByHospital_IdAndDoctor_IdAndDate(
                hospitalId, doctorId, date).orElseGet(() -> new DoctorAvailability(hospital, doctor, date,
                        Availability.FALSE, request.workingStartTime(), request.workingEndTime()));
        availability.setAvailable(request.available());
        if (request.workingStartTime() != null && request.workingEndTime() != null) {
            availability.setWorkingHours(request.workingStartTime(), request.workingEndTime());
        }
        doctorAvailabilityRepository.save(availability);
        return new DoctorDateAvailabilityResponse(doctorId, date, request.available(),
                UserUtil.isAvailable(request.available()) ? "Doctor availability updated by admin." : "Doctor marked unavailable by admin.");
    }

    @Transactional
    public Map<String, Object> applyDoctorLeave(Long doctorId, LocalDate date, String remark) {
        var doctor = doctorInCurrentHospital(doctorId);
        return submitLeaveRequest(doctor, date, remark);
    }

    @Transactional
    public Map<String, Object> applyMyDoctorLeave(String email, LocalDate date, String remark) {
        var doctor = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        var membership = membershipRepository.findByHospital_IdAndUser_IdAndEnabledTrue(
                        HospitalContext.requireHospitalId(), doctor.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found in this hospital."));
        if (membership.getRole() != com.aman.hospital_management.model.Role.DOCTOR) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only doctors can apply for leave.");
        }
        return submitLeaveRequest(doctor, date, remark);
    }

    @Transactional
    public Map<String, Object> decideDoctorLeave(Long doctorId, LocalDate date, boolean approve) {
        doctorInCurrentHospital(doctorId);
        var availability = doctorAvailabilityRepository.findByHospital_IdAndDoctor_IdAndDate(
                        HospitalContext.requireHospitalId(), doctorId, date)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Leave request not found."));
        if (availability.getAvailable() != Availability.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only pending leave requests can be decided.");
        }
        Availability result = approve ? Availability.FALSE : Availability.TRUE;
        availability.setAvailable(result);
        doctorAvailabilityRepository.save(availability);
        return Map.of("doctorId", doctorId, "date", date, "available", result,
                "remark", availability.getLeaveRemark(),
                "message", approve ? "Doctor leave approved." : "Doctor leave rejected.");
    }

    @Transactional(readOnly = true)
    public List<DoctorLeaveRequestResponse> getPendingDoctorLeaves() {
        return doctorAvailabilityRepository.findByHospital_IdAndAvailableOrderByDateAsc(
                        HospitalContext.requireHospitalId(), Availability.PENDING).stream()
                .map(day -> new DoctorLeaveRequestResponse(day.getDoctor().getId(), day.getDoctor().getName(),
                        day.getDate(), day.getAvailable(), day.getLeaveRemark()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DoctorLeaveRequestResponse> getApprovedDoctorLeaves() {
        return doctorAvailabilityRepository.findByHospital_IdAndAvailableOrderByDateAsc(
                        HospitalContext.requireHospitalId(), Availability.FALSE).stream()
                .map(day -> new DoctorLeaveRequestResponse(day.getDoctor().getId(), day.getDoctor().getName(),
                        day.getDate(), day.getAvailable(), day.getLeaveRemark()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DoctorLeaveRequestResponse> getRejectedDoctorLeaves() {
        return doctorAvailabilityRepository.findByHospital_IdAndAvailableOrderByDateAsc(
                        HospitalContext.requireHospitalId(), Availability.TRUE).stream()
                .map(day -> new DoctorLeaveRequestResponse(day.getDoctor().getId(), day.getDoctor().getName(),
                        day.getDate(), day.getAvailable(), day.getLeaveRemark()))
                .toList();
    }

    private Map<String, Object> submitLeaveRequest(com.aman.hospital_management.model.AppUser doctor, LocalDate date,
                                                   String remark) {
        LocalDate today = LocalDate.now();
        if (date == null || date.isBefore(today)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Leave date must be today or a future date.");
        }
        Long hospitalId = HospitalContext.requireHospitalId();
        var availability = doctorAvailabilityRepository.findByHospital_IdAndDoctor_IdAndDate(hospitalId, doctor.getId(), date)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "Doctor is not marked available on this date; leave can only be applied to an available doctor."));
        if (availability.getAvailable() != Availability.TRUE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Doctor is not marked available on this date; leave can only be applied to an available doctor.");
        }
        availability.setAvailable(Availability.PENDING);
        availability.setLeaveRemark(remark.trim());
        doctorAvailabilityRepository.save(availability);
        return Map.of("doctorId", doctor.getId(), "date", date, "available", Availability.PENDING,
                "remark", availability.getLeaveRemark(),
                "message", "Doctor leave request submitted for admin approval.");
    }

    private com.aman.hospital_management.model.AppUser doctorInCurrentHospital(Long doctorId) {
        var membership = membershipRepository.findByHospital_IdAndUser_IdAndEnabledTrue(
                        HospitalContext.requireHospitalId(), doctorId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Doctor not found in this hospital."));
        if (membership.getRole() != com.aman.hospital_management.model.Role.DOCTOR) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "User must have the DOCTOR role in this hospital.");
        }
        return membership.getUser();
    }

    @Transactional
    public Map<String, Object> setDoctorAvailabilitySchedule(String email, DoctorAvailabilityScheduleRequest request) {
        var doctor = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Long hospitalId = HospitalContext.requireHospitalId();
        var membership = membershipRepository.findByHospital_IdAndUser_IdAndEnabledTrue(hospitalId, doctor.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found in this hospital."));
        if (membership.getRole() != com.aman.hospital_management.model.Role.DOCTOR) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only doctors can update their availability schedule.");
        }
        LocalDate today = LocalDate.now();
        LocalDate maxDate = today.plusMonths(2);
        if (request.startDate().isBefore(today) || request.endDate().isBefore(request.startDate())
                || request.endDate().isAfter(maxDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Schedule dates must be from today through " + maxDate + " and span no more than two months.");
        }
        if (request.workingEndTime().isBefore(request.workingStartTime().plusMinutes(20))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Working hours must allow at least one 20-minute appointment slot.");
        }
        Set<LocalDate> availableDates = request.availableDates() == null ? Set.of() : request.availableDates();
        Set<LocalDate> unavailableDates = request.unavailableDates() == null ? Set.of() : request.unavailableDates();
        if (availableDates.stream().anyMatch(date -> date.isBefore(request.startDate()) || date.isAfter(request.endDate()))
                || unavailableDates.stream().anyMatch(date -> date.isBefore(request.startDate()) || date.isAfter(request.endDate()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Every date override must be inside the schedule range.");
        }
        if (availableDates.stream().anyMatch(unavailableDates::contains)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A date cannot be both available and unavailable.");
        }

        var hospital = hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Hospital not found."));
        var existing = doctorAvailabilityRepository.findByHospital_IdAndDoctor_IdAndDateBetween(
                hospitalId, doctor.getId(), request.startDate(), request.endDate()).stream()
                .collect(Collectors.toMap(com.aman.hospital_management.model.DoctorAvailability::getDate, Function.identity()));
        var updates = new java.util.ArrayList<com.aman.hospital_management.model.DoctorAvailability>();
        for (LocalDate date = request.startDate(); !date.isAfter(request.endDate()); date = date.plusDays(1)) {
            boolean available = (request.availableDays().contains(date.getDayOfWeek()) || availableDates.contains(date))
                    && !unavailableDates.contains(date);
            var day = existing.get(date);
            if (day == null) day = new com.aman.hospital_management.model.DoctorAvailability(hospital, doctor, date,
                    available ? Availability.TRUE : Availability.FALSE, request.workingStartTime(), request.workingEndTime());
            else {
                day.setAvailable(available ? Availability.TRUE : Availability.FALSE);
                day.setWorkingHours(request.workingStartTime(), request.workingEndTime());
            }
            updates.add(day);
        }
        doctorAvailabilityRepository.saveAll(updates);
        return Map.ofEntries(
                Map.entry("doctorId", doctor.getId()),
                Map.entry("startDate", request.startDate()),
                Map.entry("endDate", request.endDate()),
                Map.entry("availableDays", request.availableDays()),
                Map.entry("availableDates", availableDates),
                Map.entry("unavailableDates", unavailableDates),
                Map.entry("workingStartTime", request.workingStartTime()),
                Map.entry("workingEndTime", request.workingEndTime()),
                Map.entry("appointmentDurationMinutes", 20),
                Map.entry("breakBetweenAppointmentsMinutes", 10),
                Map.entry("updatedDates", updates.size()));
    }

    @Transactional(readOnly = true)
    public List<UserDirectoryResponse> getAllUsers() {
        return membershipRepository.findByHospital_IdAndEnabledTrueOrderByUser_NameAsc(HospitalContext.requireHospitalId()).stream()
                .map(membership -> {
                    var user = membership.getUser();
                    return new UserDirectoryResponse(user.getId(), user.getName(), user.getEmail(), membership.getRole(),
                            user.isEnabled(), user.getContactNumber(), user.getGender(), user.getDateOfBirth(),
                            user.getProfileImageUrl(), user.getSpecialization(),
                            user.getMrnNumber(),
                            user.getCreatedAt(), user.getUpdatedAt());
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public UserDirectoryResponse getUserById(Long id) {
        var membership = membershipRepository.findByHospital_IdAndUser_IdAndEnabledTrue(HospitalContext.requireHospitalId(), id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"));
        var user = membership.getUser();

        return new UserDirectoryResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                membership.getRole(),
                user.isEnabled(),
                user.getContactNumber(),
                user.getGender(),
                user.getDateOfBirth(),
                user.getProfileImageUrl(),
                user.getSpecialization(),
                user.getMrnNumber(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }

}
