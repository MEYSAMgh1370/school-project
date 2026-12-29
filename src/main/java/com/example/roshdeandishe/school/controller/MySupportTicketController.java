package com.example.roshdeandishe.school.controller;

import com.example.roshdeandishe.school.SupportTicketFacade;
import com.example.roshdeandishe.school.SupportTicketFacade.Page;
import com.example.roshdeandishe.school.SupportTicketFacade.Reply;
import com.example.roshdeandishe.school.SupportTicketFacade.Status;
import com.example.roshdeandishe.school.SupportTicketFacade.Ticket;
import com.example.roshdeandishe.school.dto.request.SupportTicketCreateRequest;
import com.example.roshdeandishe.school.dto.request.SupportTicketReplyRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The facade authorizes the requester in the school named in the self-service path. */
@RestController
@RequestMapping("/api/me/schools/{schoolId}/support-tickets")
public class MySupportTicketController {

    private final SupportTicketFacade tickets;

    public MySupportTicketController(SupportTicketFacade tickets) {
        this.tickets = tickets;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Ticket create(@PathVariable long schoolId, @RequestBody SupportTicketCreateRequest request) {
        return tickets.create(schoolId, request.subject(), request.body());
    }

    @GetMapping
    public Page<Ticket> list(@PathVariable long schoolId, @RequestParam(required = false) Status status,
                             @RequestParam(defaultValue = "0") int page) {
        return tickets.listForRequester(schoolId, status, page);
    }

    @GetMapping("/{ticketId}")
    public Ticket get(@PathVariable long schoolId, @PathVariable long ticketId) {
        return tickets.getForRequester(schoolId, ticketId);
    }

    @GetMapping("/{ticketId}/replies")
    public Page<Reply> replies(@PathVariable long schoolId, @PathVariable long ticketId,
                               @RequestParam(defaultValue = "0") int page) {
        return tickets.repliesForRequester(schoolId, ticketId, page);
    }

    @PostMapping("/{ticketId}/replies")
    @ResponseStatus(HttpStatus.CREATED)
    public Reply reply(@PathVariable long schoolId, @PathVariable long ticketId,
                       @RequestBody SupportTicketReplyRequest request) {
        return tickets.replyAsRequester(schoolId, ticketId, request.body());
    }
}
