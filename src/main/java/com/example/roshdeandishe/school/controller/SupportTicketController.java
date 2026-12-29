package com.example.roshdeandishe.school.controller;

import com.example.roshdeandishe.iam.shared.RequiresModule;
import com.example.roshdeandishe.iam.shared.RequiresPermission;
import com.example.roshdeandishe.platform.TenantContext;
import com.example.roshdeandishe.school.SupportTicketFacade;
import com.example.roshdeandishe.school.SupportTicketFacade.Page;
import com.example.roshdeandishe.school.SupportTicketFacade.Reply;
import com.example.roshdeandishe.school.SupportTicketFacade.StaffTicket;
import com.example.roshdeandishe.school.SupportTicketFacade.Status;
import com.example.roshdeandishe.school.dto.request.SupportTicketReplyRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/schools/{schoolId}/support-tickets")
@RequiresModule("SCHOOL_COMMUNICATIONS")
@RequiresPermission("SUPPORT_TICKET_MANAGE")
public class SupportTicketController {

    private final SupportTicketFacade tickets;

    public SupportTicketController(SupportTicketFacade tickets) {
        this.tickets = tickets;
    }

    @GetMapping
    public Page<StaffTicket> list(@PathVariable long schoolId, @RequestParam(required = false) Status status,
                                  @RequestParam(defaultValue = "0") int page) {
        TenantContext.requireMatches(schoolId);
        return tickets.listForStaff(schoolId, status, page);
    }

    @GetMapping("/{ticketId}")
    public StaffTicket get(@PathVariable long schoolId, @PathVariable long ticketId) {
        TenantContext.requireMatches(schoolId);
        return tickets.getForStaff(schoolId, ticketId);
    }

    @GetMapping("/{ticketId}/replies")
    public Page<Reply> replies(@PathVariable long schoolId, @PathVariable long ticketId,
                               @RequestParam(defaultValue = "0") int page) {
        TenantContext.requireMatches(schoolId);
        return tickets.repliesForStaff(schoolId, ticketId, page);
    }

    @PostMapping("/{ticketId}/replies")
    @ResponseStatus(HttpStatus.CREATED)
    public Reply reply(@PathVariable long schoolId, @PathVariable long ticketId,
                       @RequestBody SupportTicketReplyRequest request) {
        TenantContext.requireMatches(schoolId);
        return tickets.replyAsStaff(schoolId, ticketId, request.body());
    }

    @PutMapping("/{ticketId}/closure")
    public StaffTicket close(@PathVariable long schoolId, @PathVariable long ticketId) {
        TenantContext.requireMatches(schoolId);
        return tickets.close(schoolId, ticketId);
    }
}
