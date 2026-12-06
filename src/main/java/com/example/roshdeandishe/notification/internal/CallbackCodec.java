package com.example.roshdeandishe.notification.internal;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * کدگذاریِ callback_data به شکل {@code "<code>:<id>"} (مثلاً {@code g:123}). بله هر callback_data را
 * حداکثر ۶۴ بایت می‌پذیرد؛ کوتاه‌ترین شکل همیشه زیر آن می‌ماند. رمزگشایی هر ورودیِ ناقص یا کدِ ناشناخته را
 * خالی برمی‌گرداند؛ اعتبارِ id را فراخواننده با {@link SubjectResolver} می‌سنجد.
 */
final class CallbackCodec {

    private static final String ADMIN_CODE = BotIntent.ADMIN_GRADE_ABOVE.code();
    private static final Pattern ADMIN_GRADE = Pattern.compile("(?:[0-9]|1[0-2])");
    private static final Pattern ADMIN_THRESHOLD = Pattern.compile("[0-9]{1,2}(?:\\.[0-9]{1,2})?");
    private static final Pattern ADMIN_DETAIL_PAGE = Pattern.compile("d(?:0|[1-9][0-9]{0,8})");

    private CallbackCodec() {
    }

    /** نتیجه‌ی رمزگشایی؛ id هنوز بررسی‌نشده است. */
    record Decoded(BotIntent intent, long id) {
    }

    record AdminGradeSelection(long schoolId, Integer gradeLevel, BigDecimal threshold, Integer detailPage) {
    }

    static String encodeAdminGrade(long schoolId, Integer gradeLevel, BigDecimal threshold) {
        String school = ADMIN_CODE + ":" + schoolId;
        if (gradeLevel == null && threshold == null) {
            return school;
        }
        String grade = school + ":" + (gradeLevel == null ? 0 : gradeLevel);
        return threshold == null ? grade : grade + ":" + threshold.toPlainString();
    }

    static String encodeAdminGradeDetails(AdminGradeSelection selection, int page) {
        return encodeAdminGrade(selection.schoolId(), selection.gradeLevel(), selection.threshold()) + ":d" + page;
    }

    static Optional<AdminGradeSelection> decodeAdminGrade(String data) {
        if (data == null || !data.startsWith(ADMIN_CODE + ":") || data.length() > 64) {
            return Optional.empty();
        }
        String[] parts = data.split(":", -1);
        if (parts.length < 3 || parts.length > 5 || !ADMIN_GRADE.matcher(parts[2]).matches()) {
            return Optional.empty();
        }
        Optional<Decoded> school = decode(parts[0] + ":" + parts[1]);
        if (school.isEmpty()) {
            return Optional.empty();
        }
        Integer grade = "0".equals(parts[2]) ? null : Integer.valueOf(parts[2]);
        if (parts.length == 3) {
            return grade == null ? Optional.empty()
                    : Optional.of(new AdminGradeSelection(school.get().id(), grade, null, null));
        }
        if (!ADMIN_THRESHOLD.matcher(parts[3]).matches()) {
            return Optional.empty();
        }
        BigDecimal threshold = new BigDecimal(parts[3]);
        if (threshold.compareTo(BigDecimal.valueOf(20)) > 0
                || (parts.length == 5 && (grade == null || !ADMIN_DETAIL_PAGE.matcher(parts[4]).matches()))) {
            return Optional.empty();
        }
        Integer page = parts.length == 5 ? Integer.parseInt(parts[4].substring(1)) : null;
        return Optional.of(new AdminGradeSelection(school.get().id(), grade, threshold, page));
    }

    static String encode(BotIntent intent, BotTarget target) {
        return intent.code() + ":" + target.id();
    }

    static Optional<Decoded> decode(String data) {
        if (data == null) {
            return Optional.empty();
        }
        int colon = data.indexOf(':');
        if (colon <= 0 || colon == data.length() - 1) {
            return Optional.empty();
        }
        String idPart = data.substring(colon + 1);
        for (int i = 0; i < idPart.length(); i++) {
            char c = idPart.charAt(i);
            if (c < '0' || c > '9') {
                return Optional.empty();
            }
        }
        long id;
        try {
            id = Long.parseLong(idPart);
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
        return BotIntent.byCode(data.substring(0, colon)).map(intent -> new Decoded(intent, id));
    }
}
