package com.example.roshdeandishe.school.controller;

import com.example.roshdeandishe.iam.shared.RequiresModule;
import com.example.roshdeandishe.iam.shared.RequiresPermission;
import com.example.roshdeandishe.platform.TenantContext;
import com.example.roshdeandishe.school.SurveyFacade;
import com.example.roshdeandishe.school.SurveyFacade.AudienceRole;
import com.example.roshdeandishe.school.SurveyFacade.Page;
import com.example.roshdeandishe.school.SurveyFacade.Report;
import com.example.roshdeandishe.school.SurveyFacade.Results;
import com.example.roshdeandishe.school.SurveyFacade.Summary;
import com.example.roshdeandishe.school.SurveyFacade.Survey;
import com.example.roshdeandishe.school.dto.request.SurveyPublishRequest;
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
@RequestMapping("/api/admin/schools/{schoolId}/surveys")
@RequiresModule("SCHOOL_COMMUNICATIONS")
@RequiresPermission("SURVEY_MANAGE")
public class SurveyController {

    private final SurveyFacade surveys;

    public SurveyController(SurveyFacade surveys) {
        this.surveys = surveys;
    }

    @GetMapping("/audiences")
    public List<AudienceRole> audiences(@PathVariable long schoolId) {
        TenantContext.requireMatches(schoolId);
        return surveys.audienceRoles(schoolId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Survey publish(@PathVariable long schoolId, @RequestBody SurveyPublishRequest request) {
        TenantContext.requireMatches(schoolId);
        return surveys.publish(schoolId, request.question(), request.options(), request.roleCodes());
    }

    @GetMapping
    public Page<Summary> list(@PathVariable long schoolId, @RequestParam(defaultValue = "0") int page) {
        TenantContext.requireMatches(schoolId);
        return surveys.listForManager(schoolId, page);
    }

    @GetMapping("/{surveyId}")
    public Survey get(@PathVariable long schoolId, @PathVariable long surveyId) {
        TenantContext.requireMatches(schoolId);
        return surveys.getForManager(schoolId, surveyId);
    }

    @PutMapping("/{surveyId}/closure")
    public Summary close(@PathVariable long schoolId, @PathVariable long surveyId) {
        TenantContext.requireMatches(schoolId);
        return surveys.close(schoolId, surveyId);
    }

    @GetMapping("/{surveyId}/results")
    public Results results(@PathVariable long schoolId, @PathVariable long surveyId) {
        TenantContext.requireMatches(schoolId);
        return surveys.results(schoolId, surveyId);
    }

    @GetMapping("/{surveyId}/reports")
    public Page<Report> reports(@PathVariable long schoolId, @PathVariable long surveyId,
                                @RequestParam(defaultValue = "0") int page) {
        TenantContext.requireMatches(schoolId);
        return surveys.reports(schoolId, surveyId, page);
    }
}
