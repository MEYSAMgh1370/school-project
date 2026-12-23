package com.example.roshdeandishe.web.controller;

import com.example.roshdeandishe.web.model.NavbarModelAssembler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SchoolPortalPageController {

    private final NavbarModelAssembler navbar;

    public SchoolPortalPageController(NavbarModelAssembler navbar) {
        this.navbar = navbar;
    }

    @GetMapping("/school-portal")
    public String schoolPortalPage(Model model) {
        model.addAttribute("navbar", navbar.forCurrentUser());
        return "school-portal";
    }
}
