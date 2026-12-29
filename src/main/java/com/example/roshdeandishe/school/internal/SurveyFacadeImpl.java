package com.example.roshdeandishe.school.internal;

import com.example.roshdeandishe.iam.AccessContext;
import com.example.roshdeandishe.iam.AccessDecision;
import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.iam.IamFacade.ModuleCode;
import com.example.roshdeandishe.iam.IamFacade.UserId;
import com.example.roshdeandishe.iam.shared.exception.IamError;
import com.example.roshdeandishe.iam.shared.exception.IamException;
import com.example.roshdeandishe.school.SchoolFacade.SchoolStatus;
import com.example.roshdeandishe.school.SurveyFacade;
import com.example.roshdeandishe.school.shared.SchoolError;
import com.example.roshdeandishe.school.shared.SchoolException;
import com.example.roshdeandishe.school.shared.SurveyError;
import com.example.roshdeandishe.school.shared.SurveyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
class SurveyFacadeImpl implements SurveyFacade {

    private static final ModuleCode MODULE = new ModuleCode("SCHOOL_COMMUNICATIONS");
    private static final int PAGE_SIZE = 20;
    private static final int FETCH_SIZE = PAGE_SIZE + 1;
    private static final int MAX_OPTIONS = 12;
    private static final int MAX_AUDIENCE_ROLES = 100;

    private final SurveyRepository surveys;
    private final SchoolRepository schools;
    private final IamFacade iam;

    SurveyFacadeImpl(SurveyRepository surveys, SchoolRepository schools, IamFacade iam) {
        this.surveys = surveys;
        this.schools = schools;
        this.iam = iam;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AudienceRole> audienceRoles(long schoolId) {
        activeSchoolUser(schoolId);
        return iam.listRoles(schoolId).stream()
                .map(role -> new AudienceRole(role.code(), role.displayName()))
                .sorted(Comparator.comparing(AudienceRole::displayName).thenComparing(AudienceRole::code))
                .toList();
    }

    @Override
    @Transactional
    public Survey publish(long schoolId, String question, List<String> options, List<String> roleCodes) {
        UserId publisher = activeSchoolUser(schoolId);
        String cleanQuestion = requiredText(question, "question", "پرسش", 500);
        List<Option> orderedOptions = validateOptions(options);
        List<String> allowedRoles = validateRoles(schoolId, roleCodes);

        Summary summary = surveys.insert(schoolId, publisher.value(), cleanQuestion);
        orderedOptions.forEach(option -> surveys.insertOption(schoolId, summary.id(), option));
        allowedRoles.forEach(role -> surveys.insertAudienceRole(schoolId, summary.id(), role));
        return survey(summary, orderedOptions, allowedRoles);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Summary> listForManager(long schoolId, int page) {
        activeSchoolUser(schoolId);
        return toPage(surveys.listForManager(schoolId, offset(page), FETCH_SIZE), page);
    }

    @Override
    @Transactional(readOnly = true)
    public Survey getForManager(long schoolId, long surveyId) {
        activeSchoolUser(schoolId);
        Summary summary = requireSurvey(schoolId, surveyId);
        List<Option> options = surveys.options(schoolId, List.of(surveyId)).getOrDefault(surveyId, List.of());
        return survey(summary, options, surveys.roleCodes(schoolId, surveyId));
    }

    @Override
    @Transactional
    public Summary close(long schoolId, long surveyId) {
        activeSchoolUser(schoolId);
        return surveys.close(schoolId, surveyId).orElseThrow(SurveyFacadeImpl::notFound);
    }

    @Override
    @Transactional(readOnly = true)
    public Results results(long schoolId, long surveyId) {
        activeSchoolUser(schoolId);
        requireSurvey(schoolId, surveyId);
        List<OptionResult> options = surveys.results(schoolId, surveyId);
        long total = options.stream().mapToLong(OptionResult::voteCount).sum();
        return new Results(surveyId, total, options);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Report> reports(long schoolId, long surveyId, int page) {
        activeSchoolUser(schoolId);
        requireSurvey(schoolId, surveyId);
        return toPage(surveys.reports(schoolId, surveyId, offset(page), FETCH_SIZE), page);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MemberSurvey> listForMember(long schoolId, int page) {
        Member member = activeMember(schoolId);
        Page<SurveyRepository.MemberRow> rows = toPage(surveys.listForMember(schoolId, member.userId(),
                member.roleCodes(), offset(page), FETCH_SIZE), page);
        List<Long> ids = rows.items().stream().map(row -> row.summary().id()).toList();
        var options = surveys.options(schoolId, ids);
        List<MemberSurvey> items = rows.items().stream().map(row -> {
            Summary summary = row.summary();
            return new MemberSurvey(summary.id(), summary.question(), summary.publishedAt(), summary.closedAt(),
                    options.getOrDefault(summary.id(), List.of()), row.voted());
        }).toList();
        return new Page<>(items, rows.page(), rows.hasNext());
    }

    @Override
    @Transactional
    public void vote(long schoolId, long surveyId, Integer optionId) {
        Member member = activeMember(schoolId);
        // Closure takes the same row lock, so a ballot cannot commit after a competing close.
        Summary survey = surveys.findEligible(schoolId, surveyId, member.roleCodes(), true)
                .orElseThrow(SurveyFacadeImpl::notFound);
        if (survey.closedAt() != null) {
            throw new SurveyException(new SurveyError.Closed());
        }
        if (optionId == null || optionId < 1 || optionId > MAX_OPTIONS) {
            throw invalid("optionId", "یکی از گزینه‌های همین نظرسنجی را انتخاب کنید.");
        }
        if (!surveys.claimParticipation(schoolId, surveyId, member.userId())) {
            throw new SurveyException(new SurveyError.AlreadyVoted());
        }
        if (!surveys.incrementOption(schoolId, surveyId, optionId)) {
            throw invalid("optionId", "یکی از گزینه‌های همین نظرسنجی را انتخاب کنید.");
        }
    }

    @Override
    @Transactional
    public void report(long schoolId, long surveyId, String reason) {
        Member member = activeMember(schoolId);
        surveys.findEligible(schoolId, surveyId, member.roleCodes(), false).orElseThrow(SurveyFacadeImpl::notFound);
        String cleanReason = requiredText(reason, "reason", "دلیل گزارش", 1000);
        if (!surveys.insertReport(schoolId, surveyId, member.userId(), cleanReason)) {
            throw new SurveyException(new SurveyError.AlreadyReported());
        }
    }

    private Summary requireSurvey(long schoolId, long surveyId) {
        return surveys.find(schoolId, surveyId).orElseThrow(SurveyFacadeImpl::notFound);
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

    private Member activeMember(long schoolId) {
        UserId user = activeSchoolUser(schoolId);
        Set<String> roles = iam.findActiveRoleCodes(user, schoolId);
        if (roles.isEmpty()) {
            throw new IamException(new IamError.MembershipNotFound(user.value(), schoolId));
        }
        var decision = iam.checkAccess(user, MODULE, new AccessContext.SchoolContext(schoolId));
        if (decision instanceof AccessDecision.Denied denied) {
            throw new IamException(new IamError.ModuleNotEntitled(MODULE.value(), schoolId, denied.reason()));
        }
        return new Member(user.value(), roles);
    }

    private List<String> validateRoles(long schoolId, List<String> roles) {
        if (roles == null || roles.isEmpty() || roles.size() > MAX_AUDIENCE_ROLES) {
            throw invalid("roleCodes", "دست‌کم یک نقش و حداکثر ۱۰۰ نقش را انتخاب کنید.");
        }
        Set<String> wanted = new HashSet<>(roles);
        Set<String> allowed = iam.listRoles(schoolId).stream().map(IamFacade.RoleInfo::code)
                .collect(Collectors.toSet());
        if (!allowed.containsAll(wanted)) {
            throw invalid("roleCodes", "فقط نقش‌های همین مدرسه را انتخاب کنید.");
        }
        return wanted.stream().sorted().toList();
    }

    private static List<Option> validateOptions(List<String> options) {
        if (options == null || options.size() < 2 || options.size() > MAX_OPTIONS) {
            throw invalid("options", "برای نظرسنجی بین ۲ تا ۱۲ گزینه وارد کنید.");
        }
        List<String> labels = options.stream().map(value -> requiredText(value, "options", "گزینه", 200)).toList();
        if (new HashSet<>(labels).size() != labels.size()) {
            throw invalid("options", "گزینه‌های نظرسنجی باید متفاوت باشند.");
        }
        return IntStream.range(0, labels.size()).mapToObj(index -> new Option(index + 1, labels.get(index))).toList();
    }

    private static String requiredText(String value, String field, String label, int maxLength) {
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
        return new Page<>(List.copyOf(items.subList(0, Math.min(items.size(), PAGE_SIZE))), page,
                items.size() > PAGE_SIZE);
    }

    private static Survey survey(Summary summary, List<Option> options, List<String> roleCodes) {
        return new Survey(summary.id(), summary.question(), summary.publishedAt(), summary.closedAt(), options, roleCodes);
    }

    private static SurveyException invalid(String field, String detail) {
        return new SurveyException(new SurveyError.InvalidInput(field, detail));
    }

    private static SurveyException notFound() {
        return new SurveyException(new SurveyError.NotFound());
    }

    private record Member(long userId, Set<String> roleCodes) {}
}
