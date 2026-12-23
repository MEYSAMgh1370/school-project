package com.example.roshdeandishe.web.controller;

import com.example.roshdeandishe.web.model.NavbarModelAssembler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SchoolPostsPageController {

    private final NavbarModelAssembler navbar;

    public SchoolPostsPageController(NavbarModelAssembler navbar) {
        this.navbar = navbar;
    }

    @GetMapping("/school-feed")
    public String feed(Model model) {
        model.addAttribute("navbar", navbar.forCurrentUser());
        return "school-feed";
    }

    @GetMapping("/school-posts")
    public String manage(Model model) {
        model.addAttribute("navbar", navbar.forCurrentUser());
        return "school-posts";
    }
}
