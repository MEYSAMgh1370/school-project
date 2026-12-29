package com.example.roshdeandishe.academic.controller;

import com.example.roshdeandishe.academic.ExtraClassFacade;
import com.example.roshdeandishe.academic.ExtraClassFacade.Page;
import com.example.roshdeandishe.academic.ExtraClassFacade.Period;
import com.example.roshdeandishe.academic.ExtraClassFacade.Session;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/schools/{schoolId}/extra-classes")
public class MyExtraClassesController {
    private final ExtraClassFacade extraClasses;

    public MyExtraClassesController(ExtraClassFacade extraClasses) {
        this.extraClasses = extraClasses;
    }

    @GetMapping
    public Page list(@PathVariable long schoolId, @RequestParam(defaultValue = "0") int page,
                     @RequestParam(defaultValue = "UPCOMING") Period period) {
        return extraClasses.myList(schoolId, page, period);
    }

    @GetMapping("/{id}")
    public Session get(@PathVariable long schoolId, @PathVariable long id) {
        return extraClasses.myGet(schoolId, id);
    }
}
