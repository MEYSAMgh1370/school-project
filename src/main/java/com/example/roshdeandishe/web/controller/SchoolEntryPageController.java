package com.example.roshdeandishe.web.controller;

import com.example.roshdeandishe.school.SchoolFacade;
import com.example.roshdeandishe.school.SchoolFacade.SchoolInfo;
import com.example.roshdeandishe.school.SchoolFacade.SchoolStatus;
import com.example.roshdeandishe.school.SchoolPortalFacade;
import com.example.roshdeandishe.web.model.SchoolEntryModel;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.security.Principal;
import java.util.Optional;

/** Resolves the public entry point and the approved profile for the requested school. */
@Controller
public class SchoolEntryPageController {

    private final SchoolFacade schoolFacade;
    private final SchoolPortalFacade portal;

    public SchoolEntryPageController(SchoolFacade schoolFacade, SchoolPortalFacade portal) {
        this.schoolFacade = schoolFacade;
        this.portal = portal;
    }

    @GetMapping("/s/{slug}")
    public String schoolEntryPage(@PathVariable String slug, Principal principal, Model model,
                                  HttpServletResponse response) {
        // A withdrawn profile must be fetched again on the next visit.
        response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
        Optional<SchoolInfo> school = schoolFacade.findSchoolBySlug(slug)
                .filter(info -> info.status() == SchoolStatus.ACTIVE);
        if (school.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        }
        model.addAttribute("model", new SchoolEntryModel(
                school.map(info -> info.id().value()).orElse(null),
                school.map(SchoolInfo::name).orElse(null),
                principal != null,
                school.flatMap(info -> portal.findPublishedProfile(info.id())).orElse(null)
        ));
        return "school-entry";
    }
}
