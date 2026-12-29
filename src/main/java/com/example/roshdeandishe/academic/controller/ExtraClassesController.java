package com.example.roshdeandishe.academic.controller;

import com.example.roshdeandishe.academic.ExtraClassFacade;
import com.example.roshdeandishe.academic.ExtraClassFacade.Choices;
import com.example.roshdeandishe.academic.ExtraClassFacade.Page;
import com.example.roshdeandishe.academic.ExtraClassFacade.Period;
import com.example.roshdeandishe.academic.ExtraClassFacade.Session;
import com.example.roshdeandishe.academic.dto.request.CreateExtraClassRequest;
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

@RestController
@RequestMapping("/api/admin/schools/{schoolId}/extra-classes")
@RequiresModule("ACADEMIC")
@RequiresPermission("EXTRA_CLASS_MANAGE")
public class ExtraClassesController {
    private final ExtraClassFacade extraClasses;

    public ExtraClassesController(ExtraClassFacade extraClasses) {
        this.extraClasses = extraClasses;
    }

    @GetMapping("/choices")
    public Choices choices(@PathVariable long schoolId) {
        TenantContext.requireMatches(schoolId);
        return extraClasses.choices(schoolId);
    }

    @GetMapping
    public Page list(@PathVariable long schoolId, @RequestParam(defaultValue = "0") int page,
                     @RequestParam(defaultValue = "UPCOMING") Period period) {
        TenantContext.requireMatches(schoolId);
        return extraClasses.list(schoolId, page, period);
    }

    @GetMapping("/{id}")
    public Session get(@PathVariable long schoolId, @PathVariable long id) {
        TenantContext.requireMatches(schoolId);
        return extraClasses.get(schoolId, id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Session create(@PathVariable long schoolId, @RequestBody CreateExtraClassRequest request) {
        TenantContext.requireMatches(schoolId);
        return extraClasses.create(schoolId, request.classId(), request.teacherUserId(), request.title(),
                request.startsAt(), request.endsAt());
    }

    @PutMapping("/{id}/cancellation")
    public Session cancel(@PathVariable long schoolId, @PathVariable long id) {
        TenantContext.requireMatches(schoolId);
        return extraClasses.cancel(schoolId, id);
    }
}
