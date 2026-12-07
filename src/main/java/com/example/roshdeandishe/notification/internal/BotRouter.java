package com.example.roshdeandishe.notification.internal;

import com.example.roshdeandishe.notification.internal.BaleClient.InlineButton;
import com.example.roshdeandishe.notification.internal.CallbackCodec.AdminGradeSelection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * مسیریابِ بات: متنِ دکمه یا callback را به یک {@link BotIntent} و پاسخِ کلاسِ مربوط می‌رساند و منوی
 * متناسب با نقشِ کاربر را می‌سازد. امنیت: {@code userId} فقط از {@link BotContext} (لینکِ بله) می‌آید و
 * شناسه‌ی داخل callback فقط «انتخاب» است؛ همیشه باید در میانِ {@link SubjectResolver#targets} همین کاربر
 * پیدا شود، وگرنه {@link BotTexts#NOT_AVAILABLE} و هیچ کلاسِ پاسخی صدا زده نمی‌شود.
 */
@Component
class BotRouter {

    private static final Logger log = LoggerFactory.getLogger(BotRouter.class);

    /** پاسخ؛ {@code choices} خالی یعنی پاسخِ ساده، وگرنه دکمه‌های اینلاینِ انتخاب. */
    record Reply(String text, List<List<InlineButton>> choices) {
        static Reply plain(String text) {
            return new Reply(text, List.of());
        }
    }

    private final SubjectResolver resolver;
    private final StudentAnswers studentAnswers;
    private final TimetableAnswers timetableAnswers;
    private final SchoolAnswers schoolAnswers;
    private final AdminGradeQuery adminGradeQuery;

    BotRouter(SubjectResolver resolver, StudentAnswers studentAnswers,
              TimetableAnswers timetableAnswers, SchoolAnswers schoolAnswers, AdminGradeQuery adminGradeQuery) {
        this.resolver = resolver;
        this.studentAnswers = studentAnswers;
        this.timetableAnswers = timetableAnswers;
        this.schoolAnswers = schoolAnswers;
        this.adminGradeQuery = adminGradeQuery;
    }

    /** فقط دکمه‌هایی که intentشان دست‌کم یک هدف دارد، دوتا در هر ردیف، و «راهنما» آخر. */
    List<List<String>> menu(BotContext ctx) {
        List<String> buttons = new ArrayList<>(allowedIntents(ctx).stream().map(BotIntent::button).toList());
        buttons.add(BotTexts.BTN_HELP);
        List<List<String>> rows = new ArrayList<>();
        for (int i = 0; i < buttons.size(); i += 2) {
            rows.add(List.copyOf(buttons.subList(i, Math.min(i + 2, buttons.size()))));
        }
        return rows;
    }

    /** متنِ راهنما فقط برای دکمه‌هایی که {@link #menu} به همین کاربر نشان می‌دهد؛ «فرزندان من» فقط برای والد. */
    String help(BotContext ctx) {
        Set<BotIntent> available = allowedIntents(ctx);
        List<String> lines = new ArrayList<>();
        addHelpLine(lines, available, BotTexts.HELP_STUDENT, BotIntent.ATTENDANCE_TODAY,
                BotIntent.ATTENDANCE_SUMMARY, BotIntent.GRADES, BotIntent.EXAMS, BotIntent.TIMETABLE_TODAY);
        addHelpLine(lines, available, BotTexts.HELP_INVOICES, BotIntent.INVOICES);
        addHelpLine(lines, available, BotTexts.HELP_TEACHER, BotIntent.TEACHER_TODAY, BotIntent.TEACHER_ROLL);
        addHelpLine(lines, available, BotTexts.HELP_EVENTS, BotIntent.EVENTS);
        addHelpLine(lines, available, BotTexts.HELP_ADMIN, BotIntent.ADMIN_GRADE_ABOVE);

        StringBuilder sb = new StringBuilder(lines.isEmpty() ? BotTexts.HELP_NOTHING_AVAILABLE : BotTexts.HELP_HEADER);
        lines.forEach(line -> sb.append('\n').append(line));
        sb.append("\n\n").append(BotTexts.HELP_COMMANDS_HEADER)
                .append('\n').append(BotTexts.helpLine(List.of(BotTexts.CMD_MY_SCHOOLS), BotTexts.HELP_MY_SCHOOLS));
        if (ctx.hasRole("PARENT")) {
            sb.append('\n').append(BotTexts.helpLine(List.of(BotTexts.CMD_MY_WARDS), BotTexts.HELP_MY_WARDS));
        }
        return sb.toString();
    }

    private static void addHelpLine(List<String> lines, Set<BotIntent> available, String description,
                                    BotIntent... intents) {
        List<String> labels = Arrays.stream(intents).filter(available::contains).map(BotIntent::button).toList();
        if (!labels.isEmpty()) {
            lines.add(BotTexts.helpLine(labels, description));
        }
    }

    /**
     * intentهایی که دست‌کم یک هدف دارند، به ترتیبِ {@link BotIntent}؛ همان دکمه‌های منو.
     */
    Set<BotIntent> allowedIntents(BotContext ctx) {
        // یک بررسیِ ارزان برای هر نوعِ هدف (نه برای هر intent)؛ بدون خواندنِ نام‌ها
        Map<BotIntent.TargetKind, Boolean> hasAny = new EnumMap<>(BotIntent.TargetKind.class);
        Set<BotIntent> available = EnumSet.noneOf(BotIntent.class);
        for (BotIntent intent : BotIntent.values()) {
            if (hasAny.computeIfAbsent(intent.targetKind(), k -> resolver.hasAny(ctx, k))) {
                available.add(intent);
            }
        }
        return available;
    }

    /** پاسخ به متنِ یک دکمه‌ی منو؛ null یعنی متن هیچ intentی نیست. */
    Reply onText(BotContext ctx, String text) {
        Optional<BotIntent> intent = BotIntent.byButton(text);
        if (intent.isEmpty()) {
            return null;
        }
        List<BotTarget> targets = resolver.targets(ctx, intent.get());
        if (targets.isEmpty()) {
            return Reply.plain(BotTexts.NOT_AVAILABLE);
        }
        if (targets.size() == 1) {
            return answer(intent.get(), ctx, targets.get(0));
        }
        return choose(intent.get(), targets);
    }

    /**
     * پاسخ به intentی که مسیریابِ متن آزاد برگزیده. هدف‌ها همین حالا دوباره از داده‌ی سرور ساخته می‌شوند؛
     * {@code studentId} (از برچسبِ انتخاب‌شده) فقط با {@code studentId} یک هدفِ دانش‌آموزیِ همین فهرست پذیرفته
     * می‌شود - هرگز با شناسه‌ی مدرسه - وگرنه {@link BotTexts#NOT_AVAILABLE}. بدون آن، تک‌هدف مستقیم پاسخ
     * می‌گیرد و چند هدف با دکمه پرسیده می‌شود.
     */
    Reply resolve(BotContext ctx, BotIntent intent, Long studentId) {
        List<BotTarget> targets = resolver.targets(ctx, intent);
        if (targets.isEmpty()) {
            return Reply.plain(BotTexts.NOT_AVAILABLE);
        }
        if (studentId != null) {
            return targets.stream()
                    .filter(t -> t instanceof BotTarget.Student s && studentId.equals(s.studentId()))
                    .findFirst()
                    .map(t -> answer(intent, ctx, t))
                    .orElseGet(() -> Reply.plain(BotTexts.NOT_AVAILABLE));
        }
        if (targets.size() == 1) {
            return answer(intent, ctx, targets.get(0));
        }
        return choose(intent, targets);
    }

    Reply resolveAdminGrade(BotContext ctx, Integer gradeLevel, BigDecimal threshold) {
        BotIntent intent = BotIntent.ADMIN_GRADE_ABOVE;
        List<BotTarget> targets = resolver.targets(ctx, intent);
        if (targets.isEmpty()) {
            return Reply.plain(BotTexts.NOT_AVAILABLE);
        }
        if (targets.size() == 1) {
            BotTarget school = targets.getFirst();
            return answer(intent, ctx, school, new AdminGradeSelection(school.id(), gradeLevel, threshold, null));
        }
        List<List<InlineButton>> choices = targets.stream().map(BotTarget.School.class::cast)
                .map(school -> List.of(new InlineButton(school.schoolName(),
                        CallbackCodec.encodeAdminGrade(school.id(), gradeLevel, threshold))))
                .toList();
        return new Reply(BotTexts.CHOOSE_SCHOOL, choices);
    }

    /** پاسخ به callback؛ id باید در هدف‌های همین کاربر باشد. */
    Reply onCallback(BotContext ctx, String data) {
        Optional<AdminGradeSelection> gradeSelection = CallbackCodec.decodeAdminGrade(data);
        if (gradeSelection.isPresent()) {
            AdminGradeSelection selection = gradeSelection.get();
            return answerCallback(ctx, BotIntent.ADMIN_GRADE_ABOVE, selection.schoolId(), selection);
        }
        Optional<CallbackCodec.Decoded> decoded = CallbackCodec.decode(data);
        return decoded.map(choice -> answerCallback(ctx, choice.intent(), choice.id(), null))
                .orElseGet(() -> Reply.plain(BotTexts.NOT_AVAILABLE));
    }

    private Reply answerCallback(BotContext ctx, BotIntent intent, long id, AdminGradeSelection selection) {
        return resolver.targets(ctx, intent).stream()
                .filter(t -> t.id() == id)
                .findFirst()
                .map(t -> answer(intent, ctx, t, selection))
                .orElseGet(() -> Reply.plain(BotTexts.NOT_AVAILABLE));
    }

    private Reply choose(BotIntent intent, List<BotTarget> targets) {
        boolean students = targets.get(0) instanceof BotTarget.Student;
        List<List<InlineButton>> rows = new ArrayList<>();
        for (BotTarget target : targets) {
            String label = switch (target) {
                case BotTarget.Student s -> BotTexts.studentChoice(s.name(), s.schoolName());
                case BotTarget.School s -> s.schoolName();
            };
            rows.add(List.of(new InlineButton(label, CallbackCodec.encode(intent, target))));
        }
        return new Reply(students ? BotTexts.CHOOSE_STUDENT : BotTexts.CHOOSE_SCHOOL, rows);
    }

    private Reply answer(BotIntent intent, BotContext ctx, BotTarget target) {
        return answer(intent, ctx, target, null);
    }

    private Reply answer(BotIntent intent, BotContext ctx, BotTarget target, AdminGradeSelection selection) {
        try {
            return switch (intent) {
                case ATTENDANCE_TODAY, ATTENDANCE_SUMMARY, GRADES, EXAMS ->
                        Reply.plain(studentAnswers.answer(intent, ctx, target));
                case TIMETABLE_TODAY, TEACHER_TODAY -> Reply.plain(timetableAnswers.answer(intent, ctx, target));
                case INVOICES, TEACHER_ROLL, EVENTS -> Reply.plain(schoolAnswers.answer(intent, ctx, target));
                case ADMIN_GRADE_ABOVE -> adminGradeQuery.answer((BotTarget.School) target, selection);
            };
        } catch (RuntimeException e) {
            // فقط شناسه‌ها و نوعِ استثنا؛ نه پیام (ممکن است داده‌ی کاربر داشته باشد)
            log.warn("Bot answer failed: intent={} userId={} targetId={} error={}",
                    intent.code(), ctx.userId().value(), target.id(), e.getClass().getSimpleName());
            return Reply.plain(BotTexts.NOT_AVAILABLE);
        }
    }
}
