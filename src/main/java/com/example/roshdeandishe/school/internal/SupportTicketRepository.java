package com.example.roshdeandishe.school.internal;

import com.example.roshdeandishe.school.SupportTicketFacade.AuthorType;
import com.example.roshdeandishe.school.SupportTicketFacade.Reply;
import com.example.roshdeandishe.school.SupportTicketFacade.Status;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

@Repository
class SupportTicketRepository {

    private static final String TICKET_COLUMNS = "id, requester_user_id, subject, created_at, updated_at, closed_at";
    private static final String REQUESTER_SCOPE = " and (:requesterId is null or requester_user_id = :requesterId)\n";

    private final JdbcClient jdbc;

    SupportTicketRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    TicketRow insertTicket(long schoolId, long requesterId, String subject, Instant createdAt) {
        return jdbc.sql("""
                insert into school.support_tickets (school_id, requester_user_id, subject, created_at, updated_at)
                values (:schoolId, :requesterId, :subject, :at, :at)
                returning
                """ + TICKET_COLUMNS)
                .param("schoolId", schoolId).param("requesterId", requesterId).param("subject", subject)
                .param("at", createdAt.atOffset(ZoneOffset.UTC))
                .query((rs, rowNum) -> ticket(rs)).single();
    }

    List<TicketRow> list(long schoolId, Long requesterId, Status status, long offset, int limit) {
        Boolean closed = status == null ? null : status == Status.CLOSED;
        return jdbc.sql("select " + TICKET_COLUMNS + " from school.support_tickets where school_id = :schoolId"
                + REQUESTER_SCOPE + """
                and (:closed is null or (closed_at is not null) = :closed)
                order by updated_at desc, id desc
                limit :limit offset :offset
                """)
                .param("schoolId", schoolId).param("requesterId", requesterId, Types.BIGINT)
                .param("closed", closed, Types.BOOLEAN).param("offset", offset).param("limit", limit)
                .query((rs, rowNum) -> ticket(rs)).list();
    }

    Optional<TicketRow> find(long schoolId, long ticketId, Long requesterId, boolean lockForUpdate) {
        return jdbc.sql("select " + TICKET_COLUMNS + " from school.support_tickets"
                + " where school_id = :schoolId and id = :ticketId"
                + REQUESTER_SCOPE + (lockForUpdate ? "for update" : ""))
                .param("schoolId", schoolId).param("ticketId", ticketId)
                .param("requesterId", requesterId, Types.BIGINT)
                .query((rs, rowNum) -> ticket(rs)).optional();
    }

    List<Reply> replies(long schoolId, long ticketId, long offset, int limit) {
        return jdbc.sql("""
                select id, author_type, body, created_at from school.support_ticket_replies
                where school_id = :schoolId and ticket_id = :ticketId
                order by id desc
                limit :limit offset :offset
                """)
                .param("schoolId", schoolId).param("ticketId", ticketId)
                .param("offset", offset).param("limit", limit)
                .query((rs, rowNum) -> reply(rs)).list();
    }

    Reply insertReply(long schoolId, long ticketId, long authorId, AuthorType authorType, String body, Instant at) {
        return jdbc.sql("""
                insert into school.support_ticket_replies (school_id, ticket_id, author_user_id, author_type, body, created_at)
                values (:schoolId, :ticketId, :authorId, :authorType, :body, :at)
                returning id, author_type, body, created_at
                """)
                .param("schoolId", schoolId).param("ticketId", ticketId).param("authorId", authorId)
                .param("authorType", authorType.name()).param("body", body).param("at", at.atOffset(ZoneOffset.UTC))
                .query((rs, rowNum) -> reply(rs)).single();
    }

    void updateActivity(long schoolId, long ticketId, Instant at) {
        jdbc.sql("""
                update school.support_tickets set updated_at = :at
                where school_id = :schoolId and id = :ticketId
                """)
                .param("at", at.atOffset(ZoneOffset.UTC)).param("schoolId", schoolId).param("ticketId", ticketId)
                .update();
    }

    TicketRow close(long schoolId, long ticketId, Instant at) {
        return jdbc.sql("""
                update school.support_tickets set closed_at = :at, updated_at = :at
                where school_id = :schoolId and id = :ticketId
                returning
                """ + TICKET_COLUMNS)
                .param("at", at.atOffset(ZoneOffset.UTC)).param("schoolId", schoolId).param("ticketId", ticketId)
                .query((rs, rowNum) -> ticket(rs)).single();
    }

    private static TicketRow ticket(ResultSet rs) throws SQLException {
        return new TicketRow(rs.getLong("id"), rs.getLong("requester_user_id"), rs.getString("subject"),
                instant(rs, "created_at"), instant(rs, "updated_at"), instant(rs, "closed_at"));
    }

    private static Reply reply(ResultSet rs) throws SQLException {
        return new Reply(rs.getLong("id"), AuthorType.valueOf(rs.getString("author_type")), rs.getString("body"),
                instant(rs, "created_at"));
    }

    private static Instant instant(ResultSet rs, String field) throws SQLException {
        OffsetDateTime value = rs.getObject(field, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    record TicketRow(long id, long requesterId, String subject, Instant createdAt, Instant updatedAt, Instant closedAt) {
        Status status() {
            return closedAt == null ? Status.OPEN : Status.CLOSED;
        }
    }
}
