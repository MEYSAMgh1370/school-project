package com.example.roshdeandishe.transportation.controller;

import com.example.roshdeandishe.iam.shared.RequiresModule;
import com.example.roshdeandishe.iam.shared.RequiresPermission;
import com.example.roshdeandishe.platform.TenantContext;
import com.example.roshdeandishe.transportation.TransportationFacade;
import com.example.roshdeandishe.transportation.TransportationFacade.CheckIn;
import com.example.roshdeandishe.transportation.TransportationFacade.CheckInKey;
import com.example.roshdeandishe.transportation.TransportationFacade.Choices;
import com.example.roshdeandishe.transportation.TransportationFacade.Kind;
import com.example.roshdeandishe.transportation.TransportationFacade.Page;
import com.example.roshdeandishe.transportation.dto.request.CorrectCheckInRequest;
import com.example.roshdeandishe.transportation.dto.request.RecordCheckInRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin/schools/{schoolId}/transport-check-ins")
@RequiresModule("TRANSPORTATION")
@RequiresPermission("TRANSPORT_CHECK_IN_MANAGE")
public class TransportCheckInController {
    private static final String CHECK_IN = "/students/{studentId}/trips/{tripDate}/{kind}";
    private final TransportationFacade transportation;

    public TransportCheckInController(TransportationFacade transportation) {
        this.transportation = transportation;
    }

    @GetMapping("/choices")
    public Choices choices(@PathVariable long schoolId) {
        TenantContext.requireMatches(schoolId);
        return transportation.choices(schoolId);
    }

    @GetMapping
    public Page list(@PathVariable long schoolId,
                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tripDate,
                     @RequestParam(defaultValue = "0") int page) {
        TenantContext.requireMatches(schoolId);
        return transportation.list(schoolId, tripDate, page);
    }

    @GetMapping(CHECK_IN)
    public CheckIn get(@PathVariable long schoolId, @PathVariable long studentId,
                       @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tripDate,
                       @PathVariable Kind kind) {
        TenantContext.requireMatches(schoolId);
        return transportation.get(schoolId, new CheckInKey(studentId, tripDate, kind));
    }

    @GetMapping(CHECK_IN + "/history")
    public List<CheckIn> history(@PathVariable long schoolId, @PathVariable long studentId,
                                @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tripDate,
                                @PathVariable Kind kind) {
        TenantContext.requireMatches(schoolId);
        return transportation.history(schoolId, new CheckInKey(studentId, tripDate, kind));
    }

    @PutMapping(CHECK_IN)
    public CheckIn record(@PathVariable long schoolId, @PathVariable long studentId,
                          @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tripDate,
                          @PathVariable Kind kind, @RequestBody RecordCheckInRequest request) {
        TenantContext.requireMatches(schoolId);
        return transportation.record(schoolId, new CheckInKey(studentId, tripDate, kind), request.occurredAt());
    }

    @PutMapping(CHECK_IN + "/correction")
    public CheckIn correct(@PathVariable long schoolId, @PathVariable long studentId,
                           @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tripDate,
                           @PathVariable Kind kind, @RequestBody CorrectCheckInRequest request) {
        TenantContext.requireMatches(schoolId);
        return transportation.correct(schoolId, new CheckInKey(studentId, tripDate, kind), request.expectedRevision(),
                request.occurredAt(), request.reason());
    }
}
