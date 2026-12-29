package com.example.roshdeandishe.academic.internal;

import com.example.roshdeandishe.academic.CounselingFacade.Appointment;
import com.example.roshdeandishe.academic.CounselingFacade.Note;
import com.example.roshdeandishe.academic.CounselingFacade.SchedulePeriod;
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
import java.util.Set;

@Repository
class CounselingRepository {
    private static final String APPOINTMENT_FIELDS = "id, student_id, counselor_user_id, starts_at, ends_at, canceled_at, revision";
    private static final String APPOINTMENTS = "academic.counseling_appointments";
    private final JdbcClient jdbc;

    CounselingRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void lockSchedule(long schoolId) {
        jdbc.sql("select 1 from pg_advisory_xact_lock(49001, hashint8(:schoolId))")
                .param("schoolId", schoolId).query(Integer.class).single();
    }

    List<Appointment> schoolSchedule(long schoolId, long offset, int limit, SchedulePeriod period) {
        return jdbc.sql("select " + APPOINTMENT_FIELDS + " from " + APPOINTMENTS
                        + " where school_id = :schoolId" + scheduleWindow(period))
                .param("schoolId", schoolId).param("offset", offset).param("limit", limit)
                .query((rs, row) -> appointment(rs)).list();
    }

    List<Appointment> ownSchedule(long schoolId, Set<Long> studentIds, Long counselorId, long offset, int limit,
                                  SchedulePeriod period) {
        String studentClause = studentIds.isEmpty() ? "" : " or student_id in (:studentIds)";
        var statement = jdbc.sql("select " + APPOINTMENT_FIELDS + " from " + APPOINTMENTS
                        + " where school_id = :schoolId and (counselor_user_id = :counselorId" + studentClause
                        + ")" + scheduleWindow(period))
                .param("schoolId", schoolId).param("counselorId", counselorId, Types.BIGINT)
                .param("offset", offset).param("limit", limit);
        if (!studentIds.isEmpty()) statement.param("studentIds", studentIds);
        return statement.query((rs, row) -> appointment(rs)).list();
    }

    private static String scheduleWindow(SchedulePeriod period) {
        return switch (period) {
            case UPCOMING -> " and canceled_at is null and ends_at > current_timestamp"
                    + " order by starts_at, id limit :limit offset :offset";
            case HISTORY -> " and (canceled_at is not null or ends_at <= current_timestamp)"
                    + " order by starts_at desc, id desc limit :limit offset :offset";
        };
    }

    Optional<Appointment> find(long schoolId, long id) {
        return jdbc.sql("select " + APPOINTMENT_FIELDS + " from " + APPOINTMENTS
                        + " where school_id = :schoolId and id = :id")
                .param("schoolId", schoolId).param("id", id).query((rs, row) -> appointment(rs)).optional();
    }

    Optional<Appointment> findAssigned(long schoolId, long id, long counselorId, boolean lock) {
        return jdbc.sql("select " + APPOINTMENT_FIELDS + " from " + APPOINTMENTS
                        + " where school_id = :schoolId and id = :id and counselor_user_id = :counselorId"
                        + (lock ? " for update" : ""))
                .param("schoolId", schoolId).param("id", id).param("counselorId", counselorId)
                .query((rs, row) -> appointment(rs)).optional();
    }

    boolean overlaps(long schoolId, long studentId, long counselorId, long excludedId, Instant start, Instant end) {
        return jdbc.sql("""
                select exists (
                    select 1 from academic.counseling_appointments
                    where school_id = :schoolId and canceled_at is null and id <> :excludedId
                      and (student_id = :studentId or counselor_user_id = :counselorId)
                      and starts_at < :end and ends_at > :start
                )
                """).param("schoolId", schoolId).param("studentId", studentId).param("counselorId", counselorId)
                .param("excludedId", excludedId).param("start", utc(start)).param("end", utc(end))
                .query(Boolean.class).single();
    }

    Appointment insert(long schoolId, long studentId, long counselorId, Instant start, Instant end) {
        return jdbc.sql("""
                insert into academic.counseling_appointments (school_id, student_id, counselor_user_id, starts_at, ends_at)
                values (:schoolId, :studentId, :counselorId, :start, :end)
                returning
                """ + APPOINTMENT_FIELDS)
                .param("schoolId", schoolId).param("studentId", studentId).param("counselorId", counselorId)
                .param("start", utc(start)).param("end", utc(end))
                .query((rs, row) -> appointment(rs)).single();
    }

    Appointment reschedule(long schoolId, long id, Instant start, Instant end) {
        return jdbc.sql("""
                update academic.counseling_appointments set starts_at = :start, ends_at = :end, revision = revision + 1
                where school_id = :schoolId and id = :id
                returning
                """ + APPOINTMENT_FIELDS)
                .param("schoolId", schoolId).param("id", id).param("start", utc(start)).param("end", utc(end))
                .query((rs, row) -> appointment(rs)).single();
    }

    Appointment cancel(long schoolId, long id) {
        return jdbc.sql("""
                update academic.counseling_appointments set canceled_at = clock_timestamp(), revision = revision + 1
                where school_id = :schoolId and id = :id
                returning
                """ + APPOINTMENT_FIELDS)
                .param("schoolId", schoolId).param("id", id).query((rs, row) -> appointment(rs)).single();
    }

    List<Note> notes(long schoolId, long id, long offset, int limit) {
        return jdbc.sql("""
                select id, body, created_at from academic.counseling_notes
                where school_id = :schoolId and appointment_id = :id
                order by id desc limit :limit offset :offset
                """)
                .param("schoolId", schoolId).param("id", id).param("offset", offset).param("limit", limit)
                .query((rs, row) -> note(rs)).list();
    }

    Note insertNote(long schoolId, long id, String body) {
        return jdbc.sql("""
                insert into academic.counseling_notes (school_id, appointment_id, body, created_at)
                values (:schoolId, :id, :body, clock_timestamp()) returning id, body, created_at
                """)
                .param("schoolId", schoolId).param("id", id).param("body", body)
                .query((rs, row) -> note(rs)).single();
    }

    private static Appointment appointment(ResultSet rs) throws SQLException {
        return new Appointment(rs.getLong("id"), rs.getLong("student_id"), rs.getLong("counselor_user_id"),
                instant(rs, "starts_at"), instant(rs, "ends_at"), instant(rs, "canceled_at"), null, null,
                rs.getLong("revision"));
    }

    private static Note note(ResultSet rs) throws SQLException {
        return new Note(rs.getLong("id"), rs.getString("body"), instant(rs, "created_at"));
    }

    private static Instant instant(ResultSet rs, String name) throws SQLException {
        var time = rs.getObject(name, OffsetDateTime.class);
        return time == null ? null : time.toInstant();
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
