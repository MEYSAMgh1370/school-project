package com.example.roshdeandishe.academic.controller;

import com.example.roshdeandishe.academic.CounselingFacade;
import com.example.roshdeandishe.academic.CounselingFacade.Appointment;
import com.example.roshdeandishe.academic.CounselingFacade.Note;
import com.example.roshdeandishe.academic.CounselingFacade.Page;
import com.example.roshdeandishe.academic.CounselingFacade.SchedulePeriod;
import com.example.roshdeandishe.academic.dto.request.CounselingNoteRequest;
import com.example.roshdeandishe.iam.shared.RequiresModule;
import com.example.roshdeandishe.iam.shared.RequiresPermission;
import com.example.roshdeandishe.platform.TenantContext;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/schools/{schoolId}/counseling-notes")
@RequiresModule("ACADEMIC")
@RequiresPermission("COUNSELING_NOTES_MANAGE")
public class CounselingNotesController {
    private final CounselingFacade counseling;

    public CounselingNotesController(CounselingFacade counseling) {
        this.counseling = counseling;
    }

    @GetMapping
    public Page<Appointment> list(@PathVariable long schoolId, @RequestParam(defaultValue = "0") int page,
                                  @RequestParam(defaultValue = "UPCOMING") SchedulePeriod period) {
        TenantContext.requireMatches(schoolId);
        return counseling.assignedSchedule(schoolId, page, period);
    }

    @GetMapping("/{appointmentId}")
    public Page<Note> notes(@PathVariable long schoolId, @PathVariable long appointmentId,
                           @RequestParam(defaultValue = "0") int page) {
        TenantContext.requireMatches(schoolId);
        return counseling.notes(schoolId, appointmentId, page);
    }

    @PostMapping("/{appointmentId}")
    @ResponseStatus(HttpStatus.CREATED)
    public Note append(@PathVariable long schoolId, @PathVariable long appointmentId,
                       @RequestBody CounselingNoteRequest request) {
        TenantContext.requireMatches(schoolId);
        return counseling.addNote(schoolId, appointmentId, request.body());
    }
}
