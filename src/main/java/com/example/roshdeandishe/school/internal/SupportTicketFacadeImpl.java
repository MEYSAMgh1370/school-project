package com.example.roshdeandishe.school.internal;

import com.example.roshdeandishe.iam.AccessContext;
import com.example.roshdeandishe.iam.AccessDecision;
import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.iam.IamFacade.ModuleCode;
import com.example.roshdeandishe.iam.IamFacade.UserId;
import com.example.roshdeandishe.iam.shared.exception.IamError;
import com.example.roshdeandishe.iam.shared.exception.IamException;
import com.example.roshdeandishe.school.SchoolFacade.SchoolStatus;
import com.example.roshdeandishe.school.SupportTicketFacade;
import com.example.roshdeandishe.school.internal.SupportTicketRepository.TicketRow;
import com.example.roshdeandishe.school.shared.SchoolError;
import com.example.roshdeandishe.school.shared.SchoolException;
import com.example.roshdeandishe.school.shared.SupportTicketError;
import com.example.roshdeandishe.school.shared.SupportTicketException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

@Service
class SupportTicketFacadeImpl implements SupportTicketFacade {

    private static final ModuleCode MODULE = new ModuleCode("SCHOOL_COMMUNICATIONS");
    private static final int PAGE_SIZE = 20;
    private static final int FETCH_SIZE = PAGE_SIZE + 1;

    private final SupportTicketRepository tickets;
    private final SchoolRepository schools;
    private final IamFacade iam;

    SupportTicketFacadeImpl(SupportTicketRepository tickets, SchoolRepository schools, IamFacade iam) {
        this.tickets = tickets;
        this.schools = schools;
        this.iam = iam;
    }

    @Override
    @Transactional
    public Ticket create(long schoolId, String subject, String body) {
        long requesterId = activeRequester(schoolId);
        String cleanSubject = requireText(subject, "subject", "موضوع", 160);
        String cleanBody = requireBody(body);
        Instant createdAt = now();
        TicketRow ticket = tickets.insertTicket(schoolId, requesterId, cleanSubject, createdAt);
        tickets.insertReply(schoolId, ticket.id(), requesterId, AuthorType.REQUESTER, cleanBody, createdAt);
        return requesterView(ticket);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Ticket> listForRequester(long schoolId, Status status, int page) {
        long requesterId = activeRequester(schoolId);
        var rows = tickets.list(schoolId, requesterId, status, offset(page), FETCH_SIZE);
        return toPage(rows.stream().map(SupportTicketFacadeImpl::requesterView).toList(), page);
    }

    @Override
    @Transactional(readOnly = true)
    public Ticket getForRequester(long schoolId, long ticketId) {
        long requesterId = activeRequester(schoolId);
        return requesterView(findTicket(schoolId, ticketId, requesterId, false));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Reply> repliesForRequester(long schoolId, long ticketId, int page) {
        long requesterId = activeRequester(schoolId);
        return replies(schoolId, ticketId, requesterId, page);
    }

    @Override
    @Transactional
    public Reply replyAsRequester(long schoolId, long ticketId, String body) {
        long requesterId = activeRequester(schoolId);
        return reply(schoolId, ticketId, requesterId, requesterId, AuthorType.REQUESTER, body);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<StaffTicket> listForStaff(long schoolId, Status status, int page) {
        activeSchoolUser(schoolId);
        var rows = toPage(tickets.list(schoolId, null, status, offset(page), FETCH_SIZE), page);
        Map<Long, String> names = iam.findUserNames(rows.items().stream().map(TicketRow::requesterId).distinct().toList());
        return new Page<>(rows.items().stream().map(row -> staffView(row, names)).toList(), page, rows.hasNext());
    }

    @Override
    @Transactional(readOnly = true)
    public StaffTicket getForStaff(long schoolId, long ticketId) {
        activeSchoolUser(schoolId);
        return staffView(findTicket(schoolId, ticketId, null, false));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Reply> repliesForStaff(long schoolId, long ticketId, int page) {
        activeSchoolUser(schoolId);
        return replies(schoolId, ticketId, null, page);
    }

    @Override
    @Transactional
    public Reply replyAsStaff(long schoolId, long ticketId, String body) {
        UserId agent = activeSchoolUser(schoolId);
        return reply(schoolId, ticketId, null, agent.value(), AuthorType.SUPPORT, body);
    }

    @Override
    @Transactional
    public StaffTicket close(long schoolId, long ticketId) {
        activeSchoolUser(schoolId);
        TicketRow ticket = findTicket(schoolId, ticketId, null, true);
        if (ticket.closedAt() == null) {
            ticket = tickets.close(schoolId, ticketId, activityTime(ticket));
        }
        return staffView(ticket);
    }

    private Page<Reply> replies(long schoolId, long ticketId, Long requesterId, int page) {
        findTicket(schoolId, ticketId, requesterId, false);
        return toPage(tickets.replies(schoolId, ticketId, offset(page), FETCH_SIZE), page);
    }

    private Reply reply(long schoolId, long ticketId, Long requesterId, long authorId, AuthorType authorType, String body) {
        // Closing locks the same row before recording the state change.
        TicketRow ticket = findTicket(schoolId, ticketId, requesterId, true);
        if (ticket.closedAt() != null) {
            throw new SupportTicketException(new SupportTicketError.Closed());
        }
        String cleanBody = requireBody(body);
        Instant at = activityTime(ticket);
        Reply reply = tickets.insertReply(schoolId, ticketId, authorId, authorType, cleanBody, at);
        tickets.updateActivity(schoolId, ticketId, at);
        return reply;
    }

    private TicketRow findTicket(long schoolId, long ticketId, Long requesterId, boolean lockForUpdate) {
        return tickets.find(schoolId, ticketId, requesterId, lockForUpdate)
                .orElseThrow(() -> new SupportTicketException(new SupportTicketError.NotFound()));
    }

    private UserId activeSchoolUser(long schoolId) {
        UserId user = iam.currentUserId();
        if (!iam.isUserActive(user)) {
            throw new IamException(new IamError.MembershipNotFound(user.value(), schoolId));
        }
        if (!schools.existsByIdAndStatus(schoolId, SchoolStatus.ACTIVE)) {
            throw new SchoolException(new SchoolError.SchoolNotFound(schoolId));
        }
        return user;
    }

    private long activeRequester(long schoolId) {
        UserId user = activeSchoolUser(schoolId);
        if (iam.findActiveRoleCodes(user, schoolId).isEmpty()) {
            throw new IamException(new IamError.MembershipNotFound(user.value(), schoolId));
        }
        var access = iam.checkAccess(user, MODULE, new AccessContext.SchoolContext(schoolId));
        if (access instanceof AccessDecision.Denied denied) {
            throw new IamException(new IamError.ModuleNotEntitled(MODULE.value(), schoolId, denied.reason()));
        }
        return user.value();
    }

    private static Ticket requesterView(TicketRow row) {
        return new Ticket(row.id(), row.subject(), row.status(), row.createdAt(), row.updatedAt(), row.closedAt());
    }

    private StaffTicket staffView(TicketRow row) {
        return staffView(row, iam.findUserNames(List.of(row.requesterId())));
    }

    private static StaffTicket staffView(TicketRow row, Map<Long, String> names) {
        return new StaffTicket(row.id(), row.subject(), row.status(), row.createdAt(), row.updatedAt(), row.closedAt(),
                names.get(row.requesterId()));
    }

    private static String requireBody(String body) {
        return requireText(body, "body", "متن پیام", 4000);
    }

    private static String requireText(String value, String field, String label, int maxLength) {
        String clean = value == null ? "" : value.strip();
        if (clean.isBlank() || clean.length() > maxLength || clean.indexOf('\0') >= 0) {
            throw invalid(field, "«" + label + "» را در محدودهٔ مجاز این فیلد وارد کنید.");
        }
        return clean;
    }

    private static long offset(int page) {
        if (page < 0) {
            throw invalid("page", "شمارهٔ صفحه نامعتبر است.");
        }
        return (long) page * PAGE_SIZE;
    }

    private static <T> Page<T> toPage(List<T> items, int page) {
        return new Page<>(List.copyOf(items.subList(0, Math.min(items.size(), PAGE_SIZE))), page, items.size() > PAGE_SIZE);
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    private static Instant activityTime(TicketRow ticket) {
        Instant at = now();
        return at.isBefore(ticket.updatedAt()) ? ticket.updatedAt() : at;
    }

    private static SupportTicketException invalid(String field, String detail) {
        return new SupportTicketException(new SupportTicketError.InvalidInput(field, detail));
    }
}
