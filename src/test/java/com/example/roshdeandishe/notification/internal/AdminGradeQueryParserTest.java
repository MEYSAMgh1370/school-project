package com.example.roshdeandishe.notification.internal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class AdminGradeQueryParserTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "پایه‌ی هفتم با نمره‌ی بالای ۱۵٫۵",
            "پايه ٧، از 15.5 بیشتر",
            "كلاس 7 که نمره‌شون ۱۵/۵ به بالاست",
            "بالای 15.5 در پایه‌ی هفتم"
    })
    void parsesPersianOrdinalsAndCommonNumericFormats(String text) {
        var parsed = AdminGradeQueryParser.parse(text);
        assertThat(parsed.gradeLevel()).isEqualTo(7);
        assertThat(parsed.threshold()).isEqualByComparingTo("15.5");
        assertThat(parsed.redactedText()).contains("[پایه]", "[نمره]").doesNotContain("هفتم", "۱۵", "15");
    }

    @Test
    void missingOrInvalidParametersDoNotTurnIntoSelections() {
        var invalid = AdminGradeQueryParser.parse("پایه ۱۳ بالای ۲۱");
        assertThat(invalid.gradeLevel()).isNull();
        assertThat(invalid.threshold()).isNull();
        assertThat(invalid.redactedText()).isEqualTo("پایه [پایه] بالای [نمره]");
        var unmarked = AdminGradeQueryParser.parse("۷ ۱۵");
        assertThat(unmarked.gradeLevel()).isNull();
        assertThat(unmarked.threshold()).isNull();
        assertThat(unmarked.redactedText()).isEqualTo("۷ ۱۵");
    }

    @Test
    void longNumbersStayRedactedEvenWhenTheyFollowAGradeMarker() {
        var parsed = AdminGradeQueryParser.parse(Pseudonymizer.withoutLongNumbers("پایه ۷ بالای ۱۲-۳۴۵۶"));
        assertThat(parsed.threshold()).isNull();
        assertThat(parsed.redactedText()).isEqualTo("پایه [پایه] بالای [عدد]");
    }
}
