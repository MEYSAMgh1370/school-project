package com.example.roshdeandishe.web.controller;

import com.example.roshdeandishe.web.model.NavbarModelAssembler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/manage-transport")
public class TransportCheckInPageController {
    private final NavbarModelAssembler navbar;

    public TransportCheckInPageController(NavbarModelAssembler navbar) {
        this.navbar = navbar;
    }

    @GetMapping
    public String list(Model model) {
        return page(model, "list");
    }

    @GetMapping("/check-in")
    public String detail(Model model) {
        return page(model, "detail");
    }

    private String page(Model model, String mode) {
        model.addAttribute("navbar", navbar.forCurrentUser());
        model.addAttribute("mode", mode);
        return "transport-check-ins";
    }
}
