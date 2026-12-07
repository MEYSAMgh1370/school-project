package com.example.roshdeandishe.notification.internal;

import com.example.roshdeandishe.notification.internal.CallbackCodec.AdminGradeSelection;
import com.example.roshdeandishe.notification.internal.CallbackCodec.Decoded;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static com.example.roshdeandishe.notification.internal.BotIntent.GRADES;
import static com.example.roshdeandishe.notification.internal.BotIntent.TEACHER_ROLL;
import static org.assertj.core.api.Assertions.assertThat;

class CallbackCodecTest {

    private static BotTarget student(long id) {
        return new BotTarget.Student(1L, id, 9L, null, "علی", "مدرسه", false);
    }

    private static BotTarget school(long id) {
        return new BotTarget.School(id, "مدرسه");
    }

    @Test
    void roundTrips() {
        assertThat(CallbackCodec.decode(CallbackCodec.encode(GRADES, student(123L))))
                .contains(new Decoded(GRADES, 123L));
        assertThat(CallbackCodec.encode(GRADES, student(123L))).isEqualTo("g:123");
    }

    @Test
    void rejectsMalformed() {
        for (String bad : new String[]{"", "g", "g:", "g:x", "zz:1", ":1", "g:1:2", "g:-1", null}) {
            assertThat(CallbackCodec.decode(bad)).as("input %s", bad).isEmpty();
        }
    }

    @Test
    void staysWithin64Bytes() {
        String data = CallbackCodec.encode(TEACHER_ROLL, school(Long.MAX_VALUE));
        assertThat(data.getBytes(StandardCharsets.UTF_8).length).isLessThanOrEqualTo(64);
    }

    @Test
    void adminSelectionRoundTripsAndKeepsOtherCallbackFormatsStrict() {
        BigDecimal threshold = new BigDecimal("17.5");
        String data = CallbackCodec.encodeAdminGrade(Long.MAX_VALUE, 12, threshold);
        assertThat(data.getBytes(StandardCharsets.UTF_8).length).isLessThanOrEqualTo(64);
        assertThat(CallbackCodec.decodeAdminGrade(data))
                .contains(new AdminGradeSelection(Long.MAX_VALUE, 12, threshold, null));
        assertThat(CallbackCodec.decodeAdminGrade("ag:10:7"))
                .contains(new AdminGradeSelection(10, 7, null, null));
        AdminGradeSelection details = new AdminGradeSelection(Long.MAX_VALUE, 12, threshold, 42);
        String detailData = CallbackCodec.encodeAdminGradeDetails(details, 42);
        assertThat(detailData.getBytes(StandardCharsets.UTF_8).length).isLessThanOrEqualTo(64);
        assertThat(CallbackCodec.decodeAdminGrade(detailData)).contains(details);
        assertThat(CallbackCodec.encodeAdminGrade(10L, null, threshold)).isEqualTo("ag:10:0:17.5");
        assertThat(CallbackCodec.decodeAdminGrade("ag:10:0:17.5"))
                .contains(new AdminGradeSelection(10, null, threshold, null));
        for (String bad : new String[]{"ag:10:", "ag:-1:7", "ag:10:13", "ag:10:7:",
                "ag:10:7:21", "ag:10:7:15.555", "ag:10:7:15:1", "ag:10:7::d0",
                "ag:10:7:15:d-1", "ag:10:7:15:d1000000000", "ag:10:0", "ag:10:0:15:d0", "g:10:7"}) {
            assertThat(CallbackCodec.decodeAdminGrade(bad)).as("input %s", bad).isEmpty();
            assertThat(CallbackCodec.decode(bad)).as("input %s", bad).isEmpty();
        }
    }

    @Test
    void everyIntentHasUniqueCodeAndButton() {
        for (BotIntent intent : BotIntent.values()) {
            assertThat(BotIntent.byCode(intent.code())).contains(intent);
            assertThat(BotIntent.byButton(intent.button())).contains(intent);
        }
        assertThat(BotIntent.byButton("x")).isEmpty();
        assertThat(BotIntent.byCode("x")).isEmpty();
    }
}
