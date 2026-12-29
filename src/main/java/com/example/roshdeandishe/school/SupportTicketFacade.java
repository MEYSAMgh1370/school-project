package com.example.roshdeandishe.school;

import java.time.Instant;
import java.util.List;

public interface SupportTicketFacade {

    Ticket create(long schoolId, String subject, String body);

    Page<Ticket> listForRequester(long schoolId, Status status, int page);

    Ticket getForRequester(long schoolId, long ticketId);

    Page<Reply> repliesForRequester(long schoolId, long ticketId, int page);

    Reply replyAsRequester(long schoolId, long ticketId, String body);

    Page<StaffTicket> listForStaff(long schoolId, Status status, int page);

    StaffTicket getForStaff(long schoolId, long ticketId);

    Page<Reply> repliesForStaff(long schoolId, long ticketId, int page);

    Reply replyAsStaff(long schoolId, long ticketId, String body);

    StaffTicket close(long schoolId, long ticketId);

    enum Status { OPEN, CLOSED }

    enum AuthorType { REQUESTER, SUPPORT }

    record Page<T>(List<T> items, int page, boolean hasNext) {}

    record Ticket(long id, String subject, Status status, Instant createdAt, Instant updatedAt, Instant closedAt) {}

    record StaffTicket(long id, String subject, Status status, Instant createdAt, Instant updatedAt, Instant closedAt,
                       String requesterName) {}

    record Reply(long id, AuthorType authorType, String body, Instant createdAt) {}
}
