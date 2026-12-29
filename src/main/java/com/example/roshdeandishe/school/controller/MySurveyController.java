package com.example.roshdeandishe.school.controller;

import com.example.roshdeandishe.school.SurveyFacade;
import com.example.roshdeandishe.school.SurveyFacade.MemberSurvey;
import com.example.roshdeandishe.school.SurveyFacade.Page;
import com.example.roshdeandishe.school.dto.request.SurveyReportRequest;
import com.example.roshdeandishe.school.dto.request.SurveyVoteRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Self-service authorization checks active membership in the path school. */
@RestController
@RequestMapping("/api/me/schools/{schoolId}/surveys")
public class MySurveyController {

    private final SurveyFacade surveys;

    public MySurveyController(SurveyFacade surveys) {
        this.surveys = surveys;
    }

    @GetMapping
    public Page<MemberSurvey> list(@PathVariable long schoolId, @RequestParam(defaultValue = "0") int page) {
        return surveys.listForMember(schoolId, page);
    }

    @PostMapping("/{surveyId}/vote")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void vote(@PathVariable long schoolId, @PathVariable long surveyId, @RequestBody SurveyVoteRequest request) {
        surveys.vote(schoolId, surveyId, request.optionId());
    }

    @PostMapping("/{surveyId}/reports")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void report(@PathVariable long schoolId, @PathVariable long surveyId,
                       @RequestBody SurveyReportRequest request) {
        surveys.report(schoolId, surveyId, request.reason());
    }
}
