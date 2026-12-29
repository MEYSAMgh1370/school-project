package com.example.roshdeandishe.academic.controller;

import com.example.roshdeandishe.academic.CounselingFacade;
import com.example.roshdeandishe.academic.CounselingFacade.Appointment;
import com.example.roshdeandishe.academic.CounselingFacade.Page;
import com.example.roshdeandishe.academic.CounselingFacade.SchedulePeriod;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/me/schools/{schoolId}/counseling-appointments")
public class MyCounselingAppointmentsController {
    private final CounselingFacade counseling;

    public MyCounselingAppointmentsController(CounselingFacade counseling) {
        this.counseling = counseling;
    }

    @GetMapping
    public Page<Appointment> list(@PathVariable long schoolId, @RequestParam(defaultValue = "0") int page,
                                  @RequestParam(defaultValue = "UPCOMING") SchedulePeriod period) {
        return counseling.mySchedule(schoolId, page, period);
    }
}
