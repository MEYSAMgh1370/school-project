package com.example.roshdeandishe.web.controller;

import com.example.roshdeandishe.web.model.NavbarModelAssembler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class NotificationsPageController {

    private final NavbarModelAssembler navbarModelAssembler;

    public NotificationsPageController(NavbarModelAssembler navbarModelAssembler) {
        this.navbarModelAssembler = navbarModelAssembler;
    }

    @GetMapping("/notifications")
    public String notifications(Model model) {
        model.addAttribute("navbar", navbarModelAssembler.forCurrentUser());
        return "notifications";
    }
}
