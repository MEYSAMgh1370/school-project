package com.example.roshdeandishe.web.controller;

import com.example.roshdeandishe.web.model.NavbarModelAssembler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ApprovalQueuePageController {

    private final NavbarModelAssembler navbarModelAssembler;

    public ApprovalQueuePageController(NavbarModelAssembler navbarModelAssembler) {
        this.navbarModelAssembler = navbarModelAssembler;
    }

    @GetMapping("/approval-queue")
    public String approvalQueue(Model model) {
        model.addAttribute("navbar", navbarModelAssembler.forCurrentUser());
        return "approval-queue";
    }
}
