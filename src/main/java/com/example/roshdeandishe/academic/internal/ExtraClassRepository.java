package com.example.roshdeandishe.academic.internal;

import com.example.roshdeandishe.academic.ExtraClassFacade.Period;
import com.example.roshdeandishe.academic.ExtraClassFacade.Session;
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
class ExtraClassRepository {
    private static final String SCHOOL_SESSIONS = """
            select e.id, e.class_id, c.name as class_name, e.teacher_user_id, e.title,
                e.starts_at, e.ends_at, e.canceled_at
            from academic.extra_classes e
            join academic.classes c on c.school_id = e.school_id and c.id = e.class_id
            where e.school_id = :schoolId
            """;

    private final JdbcClient jdbc;

    ExtraClassRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void lockSchedule(long schoolId) {
        jdbc.sql("select 1 from pg_advisory_xact_lock(52001, hashint8(:schoolId))")
                .param("schoolId", schoolId).query(Integer.class).single();
    }

    Optional<Session> find(long schoolId, long id) {
        return jdbc.sql(SCHOOL_SESSIONS + " and e.id = :id")
                .param("schoolId", schoolId).param("id", id)
                .query((rs, row) -> session(rs)).optional();
    }

    List<Session> list(long schoolId, long offset, int limit, Period period) {
        return jdbc.sql(SCHOOL_SESSIONS + scheduleWindow(period))
                .param("schoolId", schoolId).param("offset", offset).param("limit", limit)
                .query((rs, row) -> session(rs)).list();
    }

    List<Session> listForViewer(long schoolId, Set<Long> classIds, Long teacherId, long offset, int limit,
                               Period period) {
        if (classIds.isEmpty() && teacherId == null) {
            return List.of();
        }
        String classroom = classIds.isEmpty() ? "" : " or e.class_id in (:classIds)";
        var query = jdbc.sql(SCHOOL_SESSIONS + " and (e.teacher_user_id = :teacherId" + classroom + ")"
                        + scheduleWindow(period))
                .param("schoolId", schoolId).param("offset", offset).param("limit", limit)
                .param("teacherId", teacherId, Types.BIGINT);
        if (!classIds.isEmpty()) {
            query.param("classIds", classIds);
        }
        return query.query((rs, row) -> session(rs)).list();
    }

    private static String scheduleWindow(Period period) {
        return switch (period) {
            case UPCOMING -> " and e.canceled_at is null and e.ends_at > current_timestamp"
                    + " order by e.starts_at, e.id limit :limit offset :offset";
            case HISTORY -> " and (e.canceled_at is not null or e.ends_at <= current_timestamp)"
                    + " order by e.starts_at desc, e.id desc limit :limit offset :offset";
        };
    }

    boolean overlaps(long schoolId, long classId, long teacherId, Instant start, Instant end) {
        return jdbc.sql("""
                select exists (
                    select 1 from academic.extra_classes
                    where school_id = :schoolId and canceled_at is null
                      and (class_id = :classId or teacher_user_id = :teacherId)
                      and starts_at < :end and ends_at > :start
                )
                """)
                .param("schoolId", schoolId).param("classId", classId).param("teacherId", teacherId)
                .param("start", utc(start)).param("end", utc(end))
                .query(Boolean.class).single();
    }

    long insert(long schoolId, long classId, long teacherId, String title, Instant start, Instant end) {
        return jdbc.sql("""
                insert into academic.extra_classes (school_id, class_id, teacher_user_id, title, starts_at, ends_at)
                values (:schoolId, :classId, :teacherId, :title, :start, :end)
                returning id
                """)
                .param("schoolId", schoolId).param("classId", classId).param("teacherId", teacherId)
                .param("title", title).param("start", utc(start)).param("end", utc(end))
                .query(Long.class).single();
    }

    void cancel(long schoolId, long id) {
        jdbc.sql("""
                update academic.extra_classes set canceled_at = clock_timestamp()
                where school_id = :schoolId and id = :id and canceled_at is null
                """)
                .param("schoolId", schoolId).param("id", id).update();
    }

    private static Session session(ResultSet rs) throws SQLException {
        return new Session(rs.getLong("id"), rs.getLong("class_id"), rs.getString("class_name"),
                rs.getLong("teacher_user_id"), null, rs.getString("title"), instant(rs, "starts_at"),
                instant(rs, "ends_at"), instant(rs, "canceled_at"));
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        var value = rs.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
