package com.example.roshdeandishe.web.controller;

import com.example.roshdeandishe.web.model.NavbarModelAssembler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class CounselingPageController {
    private final NavbarModelAssembler navbar;

    public CounselingPageController(NavbarModelAssembler navbar) {
        this.navbar = navbar;
    }

    @GetMapping("/manage-counseling")
    public String manage(Model model) {
        return page(model, "staff");
    }

    @GetMapping("/my-counseling")
    public String family(Model model) {
        return page(model, "family");
    }

    @GetMapping("/counseling-notes")
    public String notes(Model model) {
        return page(model, "notes");
    }

    private String page(Model model, String mode) {
        model.addAttribute("navbar", navbar.forCurrentUser());
        model.addAttribute("mode", mode);
        return "counseling";
    }
}
