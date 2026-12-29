package com.example.roshdeandishe.academic.controller;

import com.example.roshdeandishe.academic.CounselingFacade;
import com.example.roshdeandishe.academic.CounselingFacade.Appointment;
import com.example.roshdeandishe.academic.CounselingFacade.BookingChoices;
import com.example.roshdeandishe.academic.CounselingFacade.Page;
import com.example.roshdeandishe.academic.CounselingFacade.SchedulePeriod;
import com.example.roshdeandishe.academic.dto.request.CounselingBookingRequest;
import com.example.roshdeandishe.academic.dto.request.CounselingCancellationRequest;
import com.example.roshdeandishe.academic.dto.request.CounselingScheduleRequest;
import com.example.roshdeandishe.iam.shared.RequiresModule;
import com.example.roshdeandishe.iam.shared.RequiresPermission;
import com.example.roshdeandishe.platform.TenantContext;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/schools/{schoolId}/counseling-appointments")
@RequiresModule("ACADEMIC")
@RequiresPermission("COUNSELING_SCHEDULE_MANAGE")
public class CounselingAppointmentsController {
    private final CounselingFacade counseling;

    public CounselingAppointmentsController(CounselingFacade counseling) {
        this.counseling = counseling;
    }

    @GetMapping
    public Page<Appointment> list(@PathVariable long schoolId, @RequestParam(defaultValue = "0") int page,
                                  @RequestParam(defaultValue = "UPCOMING") SchedulePeriod period) {
        TenantContext.requireMatches(schoolId);
        return counseling.schoolSchedule(schoolId, page, period);
    }

    @GetMapping("/{id}")
    public Appointment appointment(@PathVariable long schoolId, @PathVariable long id) {
        TenantContext.requireMatches(schoolId);
        return counseling.scheduledAppointment(schoolId, id);
    }

    @GetMapping("/choices")
    public BookingChoices choices(@PathVariable long schoolId) {
        TenantContext.requireMatches(schoolId);
        return counseling.bookingChoices(schoolId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Appointment book(@PathVariable long schoolId, @RequestBody CounselingBookingRequest request) {
        TenantContext.requireMatches(schoolId);
        return counseling.book(schoolId, request.studentId(), request.counselorUserId(), request.startsAt(), request.endsAt());
    }

    @PutMapping("/{id}/schedule")
    public Appointment reschedule(@PathVariable long schoolId, @PathVariable long id,
                                  @RequestBody CounselingScheduleRequest request) {
        TenantContext.requireMatches(schoolId);
        return counseling.reschedule(schoolId, id, request.startsAt(), request.endsAt(), request.expectedRevision());
    }

    @PutMapping("/{id}/cancellation")
    public Appointment cancel(@PathVariable long schoolId, @PathVariable long id,
                              @RequestBody CounselingCancellationRequest request) {
        TenantContext.requireMatches(schoolId);
        return counseling.cancel(schoolId, id, request.expectedRevision());
    }
}
