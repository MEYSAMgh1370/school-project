package com.example.roshdeandishe.school;

import java.time.Instant;
import java.util.List;

public interface SurveyFacade {

    List<AudienceRole> audienceRoles(long schoolId);

    Survey publish(long schoolId, String question, List<String> options, List<String> roleCodes);

    Page<Summary> listForManager(long schoolId, int page);

    Survey getForManager(long schoolId, long surveyId);

    Summary close(long schoolId, long surveyId);

    Results results(long schoolId, long surveyId);

    Page<Report> reports(long schoolId, long surveyId, int page);

    Page<MemberSurvey> listForMember(long schoolId, int page);

    void vote(long schoolId, long surveyId, Integer optionId);

    void report(long schoolId, long surveyId, String reason);

    record AudienceRole(String code, String displayName) {}

    record Page<T>(List<T> items, int page, boolean hasNext) {}

    record Summary(long id, String question, Instant publishedAt, Instant closedAt) {}

    record Option(int id, String label) {}

    record Survey(long id, String question, Instant publishedAt, Instant closedAt,
                  List<Option> options, List<String> roleCodes) {}

    record MemberSurvey(long id, String question, Instant publishedAt, Instant closedAt,
                        List<Option> options, boolean voted) {}

    record OptionResult(int id, String label, long voteCount) {}

    record Results(long surveyId, long totalVotes, List<OptionResult> options) {}

    record Report(long id, String reason, Instant reportedAt) {}
}
