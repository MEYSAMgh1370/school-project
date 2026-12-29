package com.example.roshdeandishe.web.controller;

import com.example.roshdeandishe.web.model.NavbarModelAssembler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DisciplineAndSurveysPageController {

    private final NavbarModelAssembler navbar;

    public DisciplineAndSurveysPageController(NavbarModelAssembler navbar) {
        this.navbar = navbar;
    }

    @GetMapping("/disciplinary-records")
    public String manageDiscipline(Model model) {
        model.addAttribute("navbar", navbar.forCurrentUser());
        return "disciplinary-records";
    }

    @GetMapping("/my-disciplinary-records")
    public String familyDiscipline(Model model) {
        model.addAttribute("navbar", navbar.forCurrentUser());
        return "my-disciplinary-records";
    }

    @GetMapping("/manage-surveys")
    public String manageSurveys(Model model) {
        model.addAttribute("navbar", navbar.forCurrentUser());
        return "manage-surveys";
    }

    @GetMapping("/surveys")
    public String surveys(Model model) {
        model.addAttribute("navbar", navbar.forCurrentUser());
        return "surveys";
    }
}
