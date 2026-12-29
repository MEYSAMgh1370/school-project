package com.example.roshdeandishe.web.controller;

import com.example.roshdeandishe.web.model.NavbarModelAssembler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SupportTicketsPageController {

    private final NavbarModelAssembler navbar;

    public SupportTicketsPageController(NavbarModelAssembler navbar) {
        this.navbar = navbar;
    }

    @GetMapping("/support-tickets")
    public String member(Model model) {
        return page(model, false);
    }

    @GetMapping("/manage-support-tickets")
    public String staff(Model model) {
        return page(model, true);
    }

    private String page(Model model, boolean staff) {
        model.addAttribute("navbar", navbar.forCurrentUser());
        model.addAttribute("staff", staff);
        return "support-tickets";
    }
}
