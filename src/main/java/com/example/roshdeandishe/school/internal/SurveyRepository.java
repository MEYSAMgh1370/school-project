package com.example.roshdeandishe.school.internal;

import com.example.roshdeandishe.school.SurveyFacade.Option;
import com.example.roshdeandishe.school.SurveyFacade.OptionResult;
import com.example.roshdeandishe.school.SurveyFacade.Report;
import com.example.roshdeandishe.school.SurveyFacade.Summary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Repository
class SurveyRepository {

    private static final String AUDIENCE_CONDITION = """
            and exists (
                select 1 from school.survey_audience_roles audience
                where audience.school_id = s.school_id and audience.survey_id = s.id
                    and audience.role_code in (:roleCodes)
            )
            """;

    private final JdbcClient jdbc;

    SurveyRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Summary insert(long schoolId, long publisherId, String question) {
        return jdbc.sql("""
                insert into school.surveys (school_id, published_by_user_id, question)
                values (:schoolId, :publisherId, :question)
                returning id, question, published_at, closed_at
                """)
                .param("schoolId", schoolId).param("publisherId", publisherId).param("question", question)
                .query((rs, rowNum) -> summary(rs)).single();
    }

    void insertAudienceRole(long schoolId, long surveyId, String roleCode) {
        jdbc.sql("""
                insert into school.survey_audience_roles (school_id, survey_id, role_code)
                values (:schoolId, :surveyId, :roleCode)
                """)
                .param("schoolId", schoolId).param("surveyId", surveyId).param("roleCode", roleCode)
                .update();
    }

    void insertOption(long schoolId, long surveyId, Option option) {
        jdbc.sql("""
                insert into school.survey_options (school_id, survey_id, option_id, label)
                values (:schoolId, :surveyId, :optionId, :label)
                """)
                .param("schoolId", schoolId).param("surveyId", surveyId)
                .param("optionId", option.id()).param("label", option.label())
                .update();
    }

    List<Summary> listForManager(long schoolId, long offset, int limit) {
        return jdbc.sql("""
                select id, question, published_at, closed_at from school.surveys
                where school_id = :schoolId
                order by published_at desc, id desc
                limit :limit offset :offset
                """)
                .param("schoolId", schoolId).param("offset", offset).param("limit", limit)
                .query((rs, rowNum) -> summary(rs)).list();
    }

    List<MemberRow> listForMember(long schoolId, long userId, Set<String> roleCodes, long offset, int limit) {
        return jdbc.sql("""
                select s.id, s.question, s.published_at, s.closed_at, exists (
                    select 1 from school.survey_participation participation
                    where participation.school_id = s.school_id and participation.survey_id = s.id
                        and participation.user_id = :userId
                ) as voted
                from school.surveys s
                where s.school_id = :schoolId
                """ + AUDIENCE_CONDITION + """
                order by s.published_at desc, s.id desc
                limit :limit offset :offset
                """)
                .param("schoolId", schoolId).param("userId", userId).param("roleCodes", roleCodes)
                .param("offset", offset).param("limit", limit)
                .query((rs, rowNum) -> new MemberRow(summary(rs), rs.getBoolean("voted"))).list();
    }

    Optional<Summary> find(long schoolId, long surveyId) {
        return jdbc.sql("""
                select id, question, published_at, closed_at from school.surveys
                where school_id = :schoolId and id = :surveyId
                """)
                .param("schoolId", schoolId).param("surveyId", surveyId)
                .query((rs, rowNum) -> summary(rs)).optional();
    }

    Optional<Summary> findEligible(long schoolId, long surveyId, Set<String> roleCodes, boolean lockForVote) {
        return jdbc.sql("""
                select s.id, s.question, s.published_at, s.closed_at from school.surveys s
                where s.school_id = :schoolId and s.id = :surveyId
                """ + AUDIENCE_CONDITION + (lockForVote ? "for update of s" : ""))
                .param("schoolId", schoolId).param("surveyId", surveyId).param("roleCodes", roleCodes)
                .query((rs, rowNum) -> summary(rs)).optional();
    }

    Map<Long, List<Option>> options(long schoolId, List<Long> surveyIds) {
        if (surveyIds.isEmpty()) {
            return Map.of();
        }
        return jdbc.sql("""
                select survey_id, option_id, label from school.survey_options
                where school_id = :schoolId and survey_id in (:surveyIds)
                order by survey_id, option_id
                """)
                .param("schoolId", schoolId).param("surveyIds", surveyIds)
                .query((rs, rowNum) -> new OptionRow(rs.getLong("survey_id"),
                        new Option(rs.getInt("option_id"), rs.getString("label"))))
                .stream().collect(Collectors.groupingBy(OptionRow::surveyId,
                        Collectors.mapping(OptionRow::option, Collectors.toUnmodifiableList())));
    }

    List<String> roleCodes(long schoolId, long surveyId) {
        return jdbc.sql("""
                select role_code from school.survey_audience_roles
                where school_id = :schoolId and survey_id = :surveyId
                order by role_code
                """)
                .param("schoolId", schoolId).param("surveyId", surveyId)
                .query(String.class).list();
    }

    Optional<Summary> close(long schoolId, long surveyId) {
        return jdbc.sql("""
                update school.surveys set closed_at = coalesce(closed_at, greatest(published_at, clock_timestamp()))
                where school_id = :schoolId and id = :surveyId
                returning id, question, published_at, closed_at
                """)
                .param("schoolId", schoolId).param("surveyId", surveyId)
                .query((rs, rowNum) -> summary(rs)).optional();
    }

    boolean claimParticipation(long schoolId, long surveyId, long userId) {
        return jdbc.sql("""
                insert into school.survey_participation (school_id, survey_id, user_id)
                values (:schoolId, :surveyId, :userId)
                on conflict (school_id, survey_id, user_id) do nothing
                """)
                .param("schoolId", schoolId).param("surveyId", surveyId).param("userId", userId)
                .update() == 1;
    }

    boolean incrementOption(long schoolId, long surveyId, int optionId) {
        return jdbc.sql("""
                update school.survey_options set vote_count = vote_count + 1
                where school_id = :schoolId and survey_id = :surveyId and option_id = :optionId
                """)
                .param("schoolId", schoolId).param("surveyId", surveyId).param("optionId", optionId)
                .update() == 1;
    }

    List<OptionResult> results(long schoolId, long surveyId) {
        return jdbc.sql("""
                select option_id, label, vote_count from school.survey_options
                where school_id = :schoolId and survey_id = :surveyId
                order by option_id
                """)
                .param("schoolId", schoolId).param("surveyId", surveyId)
                .query((rs, rowNum) -> new OptionResult(rs.getInt("option_id"), rs.getString("label"),
                        rs.getLong("vote_count"))).list();
    }

    boolean insertReport(long schoolId, long surveyId, long userId, String reason) {
        return jdbc.sql("""
                insert into school.survey_reports (school_id, survey_id, reporter_user_id, reason)
                values (:schoolId, :surveyId, :userId, :reason)
                on conflict (school_id, survey_id, reporter_user_id) do nothing
                """)
                .param("schoolId", schoolId).param("surveyId", surveyId).param("userId", userId)
                .param("reason", reason).update() == 1;
    }

    List<Report> reports(long schoolId, long surveyId, long offset, int limit) {
        return jdbc.sql("""
                select id, reason, reported_at from school.survey_reports
                where school_id = :schoolId and survey_id = :surveyId
                order by reported_at desc, id desc
                limit :limit offset :offset
                """)
                .param("schoolId", schoolId).param("surveyId", surveyId)
                .param("offset", offset).param("limit", limit)
                .query((rs, rowNum) -> new Report(rs.getLong("id"), rs.getString("reason"),
                        readInstant(rs, "reported_at"))).list();
    }

    private static Summary summary(ResultSet rs) throws SQLException {
        return new Summary(rs.getLong("id"), rs.getString("question"), readInstant(rs, "published_at"),
                readInstant(rs, "closed_at"));
    }

    private static Instant readInstant(ResultSet rs, String field) throws SQLException {
        OffsetDateTime value = rs.getObject(field, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    record MemberRow(Summary summary, boolean voted) {}

    private record OptionRow(long surveyId, Option option) {}
}
