package com.example.roshdeandishe.notification.internal;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

final class AdminGradeQueryParser {

    private static final String START_WORD = "(?<![\\p{L}\\p{N}])";
    private static final String END_WORD = "(?![\\p{L}\\p{N}]|\\.[0-9])";
    private static final String NUMBER = "-?[0-9]+(?:\\.[0-9]+)?";
    private static final Pattern GRADE = Pattern.compile(START_WORD + "(?:پایه(?:\\s*ی)?|کلاس)\\s+"
            + "(?<grade>[0-9]+|" + String.join("|", PersianText.GRADE_ORDINALS) + ")"
            + END_WORD, Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern THRESHOLD = Pattern.compile(START_WORD + "(?:"
            + "(?:بالای|بالاتر\\s+از|بیشتر\\s+از|بیش\\s+از)\\s+(?<direct>" + NUMBER + ")"
            + "|از\\s+(?<from>" + NUMBER + ")\\s+(?:بالاتر|بیشتر)"
            + "|(?<trailing>" + NUMBER + ")\\s+(?:به\\s+بالا(?:ست)?|و\\s+بالاتر))"
            + END_WORD, Pattern.UNICODE_CHARACTER_CLASS);

    record Parsed(Integer gradeLevel, BigDecimal threshold, String redactedText) {
    }

    private record Span(int start, int end, String value, String label) {
        static Span of(Matcher matcher, String group, String label) {
            return new Span(matcher.start(group), matcher.end(group), matcher.group(group), label);
        }

        boolean overlaps(Span other) {
            return other != null && start < other.end && other.start < end;
        }
    }

    private AdminGradeQueryParser() {
    }

    static Parsed parse(String text) {
        String normalized = normalizeForMatching(text);
        Matcher gradeMatch = GRADE.matcher(normalized);
        Span grade = gradeMatch.find() ? Span.of(gradeMatch, "grade", BotTexts.LABEL_GRADE_LEVEL) : null;
        Span threshold = findThreshold(normalized, grade);
        StringBuilder redacted = new StringBuilder(text);
        Stream.of(grade, threshold).filter(Objects::nonNull)
                .sorted(Comparator.comparingInt(Span::start).reversed())
                .forEach(span -> redacted.replace(span.start(), span.end(), span.label()));
        return new Parsed(gradeLevel(grade), thresholdValue(threshold), redacted.toString());
    }

    private static Span findThreshold(String text, Span grade) {
        Matcher matcher = THRESHOLD.matcher(text);
        while (matcher.find()) {
            String group = matcher.group("direct") != null ? "direct"
                    : matcher.group("from") != null ? "from" : "trailing";
            Span span = Span.of(matcher, group, BotTexts.LABEL_GRADE_THRESHOLD);
            if (!span.overlaps(grade)) {
                return span;
            }
        }
        return null;
    }

    private static Integer gradeLevel(Span grade) {
        if (grade == null) {
            return null;
        }
        int ordinal = PersianText.GRADE_ORDINALS.indexOf(grade.value());
        if (ordinal >= 0) {
            return ordinal + 1;
        }
        if (grade.value().length() <= 2) {
            int value = Integer.parseInt(grade.value());
            if (value >= 1 && value <= 12) {
                return value;
            }
        }
        return null;
    }

    private static BigDecimal thresholdValue(Span threshold) {
        if (threshold == null) {
            return null;
        }
        BigDecimal value = new BigDecimal(threshold.value());
        return value.scale() <= 2 && value.signum() >= 0 && value.compareTo(BigDecimal.valueOf(20)) <= 0
                ? value : null;
    }

    // Keep the match offsets aligned with the original text for redaction.
    private static String normalizeForMatching(String text) {
        StringBuilder normalized = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            normalized.append(switch (c) {
                case '۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹' -> (char) ('0' + c - '۰');
                case '٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩' -> (char) ('0' + c - '٠');
                case 'ي', 'ى' -> 'ی';
                case 'ك' -> 'ک';
                case '\u200C' -> ' ';
                case '٫', '/' -> '.';
                default -> c;
            });
        }
        return normalized.toString();
    }
}
