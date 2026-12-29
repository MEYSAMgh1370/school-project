package com.example.roshdeandishe.web.controller;

import com.example.roshdeandishe.web.model.NavbarModelAssembler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ExtraClassesPageController {
    private final NavbarModelAssembler navbar;

    public ExtraClassesPageController(NavbarModelAssembler navbar) {
        this.navbar = navbar;
    }

    @GetMapping("/manage-extra-classes")
    public String staff(Model model) {
        return page(model, "staff");
    }

    @GetMapping("/my-extra-classes")
    public String mine(Model model) {
        return page(model, "mine");
    }

    private String page(Model model, String mode) {
        model.addAttribute("navbar", navbar.forCurrentUser());
        model.addAttribute("mode", mode);
        return "extra-classes";
    }
}
