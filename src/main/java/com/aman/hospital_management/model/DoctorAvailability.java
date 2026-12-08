package com.aman.hospital_management.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "doctor_availability", uniqueConstraints = @UniqueConstraint(
        name = "uk_doctor_availability_day", columnNames = {"hospital_id", "doctor_id", "availability_date"}))
public class DoctorAvailability {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hospital_id", nullable = false)
    private Hospital hospital;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    private AppUser doctor;

    @Column(name = "availability_date", nullable = false)
    private LocalDate date;

    @Enumerated(EnumType.STRING)
    @Column(name = "available", nullable = false)
    private Availability available = Availability.TRUE;

    @Column(name = "working_start_time")
    private LocalTime workingStartTime;

    @Column(name = "working_end_time")
    private LocalTime workingEndTime;

    @Column(name = "leave_remark", columnDefinition = "TEXT")
    private String leaveRemark;

    protected DoctorAvailability() { }
    public DoctorAvailability(Hospital hospital, AppUser doctor, LocalDate date, Availability available,
                              LocalTime workingStartTime, LocalTime workingEndTime) {
        this.hospital = hospital;
        this.doctor = doctor;
        this.date = date;
        this.available = available == null ? Availability.TRUE : available;
        this.workingStartTime = workingStartTime;
        this.workingEndTime = workingEndTime;
    }
    public void setAvailable(Availability available) { this.available = available == null ? Availability.TRUE : available; }
    public void setWorkingHours(LocalTime start, LocalTime end) { this.workingStartTime = start; this.workingEndTime = end; }
    public Availability getAvailable() { return available == null ? Availability.TRUE : available; }
    public void setLeaveRemark(String leaveRemark) { this.leaveRemark = leaveRemark; }
    public String getLeaveRemark() { return leaveRemark; }

    @PrePersist
    @PreUpdate
    private void defaultAvailability() {
        if (available == null) available = Availability.TRUE;
    }
    public LocalTime getWorkingStartTime() { return workingStartTime; }
    public LocalTime getWorkingEndTime() { return workingEndTime; }
    public AppUser getDoctor() { return doctor; }
    public LocalDate getDate() { return date; }
}
