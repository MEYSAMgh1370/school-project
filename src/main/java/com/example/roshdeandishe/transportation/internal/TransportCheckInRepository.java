package com.example.roshdeandishe.transportation.internal;

import com.example.roshdeandishe.transportation.TransportationFacade.Alert;
import com.example.roshdeandishe.transportation.TransportationFacade.CheckIn;
import com.example.roshdeandishe.transportation.TransportationFacade.CheckInKey;
import com.example.roshdeandishe.transportation.TransportationFacade.Kind;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

@Repository
class TransportCheckInRepository {
    private static final String COLUMNS = "id, student_id, trip_date, kind, revision, occurred_at, actor_user_id, recorded_at, reason";
    private static final String BY_KEY = """
             where school_id = :schoolId and student_id = :studentId and trip_date = :tripDate and kind = :kind
            """;
    private final JdbcClient jdbc;

    TransportCheckInRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void lockSchool(long schoolId) {
        jdbc.sql("select 1 from pg_advisory_xact_lock(51001, hashint8(:schoolId))")
                .param("schoolId", schoolId).query(Integer.class).single();
    }

    Optional<CheckIn> first(long schoolId, CheckInKey key) {
        return byKey(schoolId, key, " and revision = 1").query((rs, row) -> read(rs)).optional();
    }

    Optional<CheckIn> latest(long schoolId, CheckInKey key) {
        return byKey(schoolId, key, " order by revision desc limit 1").query((rs, row) -> read(rs)).optional();
    }

    List<CheckIn> history(long schoolId, CheckInKey key) {
        return byKey(schoolId, key, " order by revision").query((rs, row) -> read(rs)).list();
    }

    List<CheckIn> list(long schoolId, LocalDate tripDate, long offset, int limit) {
        return jdbc.sql("select distinct on (student_id, kind) " + COLUMNS + """
                  from transportation.check_in_revisions
                  where school_id = :schoolId and trip_date = :tripDate
                  order by student_id, kind, revision desc limit :limit offset :offset
                """).param("schoolId", schoolId).param("tripDate", tripDate).param("offset", offset).param("limit", limit)
                .query((rs, row) -> read(rs)).list();
    }

    List<Alert> guardianAlerts(long schoolId, List<Long> studentIds, Instant since) {
        return jdbc.sql("""
                select id, student_id, trip_date, kind, revision, occurred_at is null as voided
                from (
                    select distinct on (student_id, trip_date, kind)
                        id, student_id, trip_date, kind, revision, occurred_at, recorded_at
                    from transportation.check_in_revisions
                    where school_id = :schoolId and student_id in (:studentIds)
                    order by student_id, trip_date, kind, revision desc
                ) latest
                where recorded_at >= :since
                order by recorded_at desc, id desc
                """).param("schoolId", schoolId).param("studentIds", studentIds).param("since", utc(since))
                .query((rs, row) -> new Alert(rs.getLong("id"), rs.getLong("student_id"),
                        rs.getObject("trip_date", LocalDate.class), Kind.valueOf(rs.getString("kind")),
                        rs.getInt("revision") > 1, rs.getBoolean("voided"))).list();
    }

    CheckIn append(long schoolId, CheckInKey key, int revision, Instant occurredAt, long actorUserId, String reason) {
        return bindKey(jdbc.sql("""
                insert into transportation.check_in_revisions
                    (school_id, student_id, trip_date, kind, revision, occurred_at, actor_user_id, recorded_at, reason)
                values (:schoolId, :studentId, :tripDate, :kind, :revision, :occurredAt, :actorUserId, clock_timestamp(), :reason)
                returning
                """ + COLUMNS), schoolId, key)
                .param("revision", revision).param("occurredAt", occurredAt == null ? null : utc(occurredAt), Types.TIMESTAMP_WITH_TIMEZONE)
                .param("actorUserId", actorUserId).param("reason", reason, Types.VARCHAR)
                .query((rs, row) -> read(rs)).single();
    }

    private JdbcClient.StatementSpec byKey(long schoolId, CheckInKey key, String suffix) {
        return bindKey(jdbc.sql("select " + COLUMNS + " from transportation.check_in_revisions" + BY_KEY + suffix),
                schoolId, key);
    }

    private static JdbcClient.StatementSpec bindKey(JdbcClient.StatementSpec statement, long schoolId, CheckInKey key) {
        return statement.param("schoolId", schoolId).param("studentId", key.studentId())
                .param("tripDate", key.tripDate()).param("kind", key.kind().name());
    }

    private static CheckIn read(ResultSet rs) throws SQLException {
        OffsetDateTime occurred = rs.getObject("occurred_at", OffsetDateTime.class);
        return new CheckIn(rs.getLong("id"), rs.getLong("student_id"), rs.getObject("trip_date", LocalDate.class),
                Kind.valueOf(rs.getString("kind")), rs.getInt("revision"), occurred == null ? null : occurred.toInstant(),
                rs.getLong("actor_user_id"), rs.getObject("recorded_at", OffsetDateTime.class).toInstant(), rs.getString("reason"));
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
