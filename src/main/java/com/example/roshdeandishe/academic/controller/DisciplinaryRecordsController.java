package com.example.roshdeandishe.academic.controller;

import com.example.roshdeandishe.academic.DisciplinaryRecordsFacade;
import com.example.roshdeandishe.academic.DisciplinaryRecordsFacade.Incident;
import com.example.roshdeandishe.academic.DisciplinaryRecordsFacade.Revision;
import com.example.roshdeandishe.academic.DisciplinaryRecordsFacade.StaffRecord;
import com.example.roshdeandishe.academic.DisciplinaryRecordsFacade.StudentChoice;
import com.example.roshdeandishe.academic.dto.request.DisciplinaryCorrectionRequest;
import com.example.roshdeandishe.academic.dto.request.DisciplinaryDraftRequest;
import com.example.roshdeandishe.academic.dto.request.DisciplinaryFinalizationRequest;
import com.example.roshdeandishe.iam.shared.RequiresModule;
import com.example.roshdeandishe.iam.shared.RequiresPermission;
import com.example.roshdeandishe.platform.TenantContext;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/schools/{schoolId}/disciplinary-records")
@RequiresModule("ACADEMIC")
@RequiresPermission("DISCIPLINE_MANAGE")
public class DisciplinaryRecordsController {
    private final DisciplinaryRecordsFacade records;

    public DisciplinaryRecordsController(DisciplinaryRecordsFacade records) {
        this.records = records;
    }

    @GetMapping
    public List<StaffRecord> list(@PathVariable Long schoolId, @RequestParam(required = false) Long studentId,
                                  @RequestParam(required = false) Long beforeId) {
        TenantContext.requireMatches(schoolId);
        return records.list(schoolId, studentId, beforeId);
    }

    @GetMapping("/students")
    public List<StudentChoice> students(@PathVariable Long schoolId) {
        TenantContext.requireMatches(schoolId);
        return records.staffStudents(schoolId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StaffRecord create(@PathVariable Long schoolId, @RequestBody DisciplinaryDraftRequest request) {
        TenantContext.requireMatches(schoolId);
        return records.create(schoolId, request.studentId(),
                new Incident(request.incidentDate(), request.title(), request.details()));
    }

    @PutMapping("/{recordId}/finalization")
    public StaffRecord finalizeRecord(@PathVariable Long schoolId, @PathVariable Long recordId,
                                     @RequestBody DisciplinaryFinalizationRequest request) {
        TenantContext.requireMatches(schoolId);
        return records.finalizeRecord(schoolId, recordId, request.expectedRevision());
    }

    @PutMapping("/{recordId}/correction")
    public StaffRecord correct(@PathVariable Long schoolId, @PathVariable Long recordId,
                               @RequestBody DisciplinaryCorrectionRequest request) {
        TenantContext.requireMatches(schoolId);
        return records.correct(schoolId, recordId, request.expectedRevision(),
                new Incident(request.incidentDate(), request.title(), request.details()), request.reason());
    }

    @GetMapping("/{recordId}/revisions")
    public List<Revision> revisions(@PathVariable Long schoolId, @PathVariable Long recordId,
                                    @RequestParam(required = false) Long beforeRevision) {
        TenantContext.requireMatches(schoolId);
        return records.revisions(schoolId, recordId, beforeRevision);
    }
}
