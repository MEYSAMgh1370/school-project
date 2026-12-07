package com.example.roshdeandishe.web.controller;

import com.example.roshdeandishe.web.model.NavbarModelAssembler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeworkPageController {

    private final NavbarModelAssembler navbarModelAssembler;

    public HomeworkPageController(NavbarModelAssembler navbarModelAssembler) {
        this.navbarModelAssembler = navbarModelAssembler;
    }

    @GetMapping("/homework")
    public String homeworkPage(Model model) {
        model.addAttribute("navbar", navbarModelAssembler.forCurrentUser());
        return "homework";
    }

    @GetMapping("/my-homework")
    public String myHomeworkPage(Model model) {
        model.addAttribute("navbar", navbarModelAssembler.forCurrentUser());
        return "my-homework";
    }
}
