package com.example.roshdeandishe.notification.internal;

import com.example.roshdeandishe.academic.AcademicFacade;
import com.example.roshdeandishe.academic.AcademicFacade.StudentId;
import com.example.roshdeandishe.academic.AcademicFacade.StudentInfo;
import com.example.roshdeandishe.exam.ExamFacade;
import com.example.roshdeandishe.finance.FinanceFacade;
import com.example.roshdeandishe.finance.InstallmentStatus;
import com.example.roshdeandishe.finance.InvoiceStatus;
import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.iam.IamFacade.UserId;
import com.example.roshdeandishe.iam.shared.exception.IamException;
import com.example.roshdeandishe.notification.NotificationInboxFacade.Type;
import com.example.roshdeandishe.notification.shared.NotificationException;
import com.example.roshdeandishe.school.SchoolFacade;
import com.example.roshdeandishe.school.SchoolFacade.ReminderEvent;
import com.example.roshdeandishe.school.SchoolFacade.SchoolId;
import com.example.roshdeandishe.school.SchoolFacade.SchoolInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class NotificationInboxFacadeImplTest {

    private static final long SCHOOL = 1L;
    private static final UserId VIEWER = new UserId(2L);
    private static final long STUDENT = 3L;

    private final IamFacade iam = mock(IamFacade.class);
    private final AcademicFacade academic = mock(AcademicFacade.class);
    private final ExamFacade exams = mock(ExamFacade.class);
    private final FinanceFacade finance = mock(FinanceFacade.class);
    private final SchoolFacade schools = mock(SchoolFacade.class);
    private final NotificationReadRepository reads = mock(NotificationReadRepository.class);
    private final NotificationInboxFacadeImpl inbox = new NotificationInboxFacadeImpl(
            iam, academic, exams, finance, schools, reads);

    @BeforeEach
    void setViewer() {
        when(iam.currentUserId()).thenReturn(VIEWER);
    }

    @Test
    void linkedGuardianSeesOverdueInstallmentAndCannotReadItAfterUnlink() {
        LocalDate past = LocalDate.now(SchoolInfo.DEFAULT_ZONE).minusDays(14);
        when(iam.findActiveRoleCodes(VIEWER, SCHOOL)).thenReturn(Set.of("PARENT"));
        when(academic.listWards(VIEWER.value(), SCHOOL))
                .thenReturn(List.of(new StudentInfo(new StudentId(STUDENT), null, SCHOOL, null)));
        when(finance.listInvoicesForStudents(SCHOOL, List.of(STUDENT)))
                .thenReturn(List.of(new FinanceFacade.InvoiceInfo(4L, SCHOOL, STUDENT,
                        BigDecimal.TEN, BigDecimal.ZERO, Instant.EPOCH, Instant.now(), InvoiceStatus.OVERDUE,
                        null, BigDecimal.ZERO)));
        when(finance.listInstallmentsForInvoices(SCHOOL, List.of(4L))).thenReturn(Map.of(4L, List.of(
                new FinanceFacade.InstallmentInfo(5L, 4L, 1, BigDecimal.TEN, BigDecimal.ZERO, past, InstallmentStatus.OVERDUE),
                new FinanceFacade.InstallmentInfo(6L, 4L, 2, BigDecimal.TEN, BigDecimal.TEN, past, InstallmentStatus.PAID))));
        var page = inbox.list(SCHOOL, 0, 1);
        assertThat(page.unreadCount()).isEqualTo(1);
        var installment = page.items().getFirst();
        assertThat(installment.type()).isEqualTo(Type.INSTALLMENT);
        assertThat(installment.overdue()).isTrue();
        verifyNoInteractions(exams);

        when(academic.listWards(VIEWER.value(), SCHOOL)).thenReturn(List.of());
        assertThatThrownBy(() -> inbox.markRead(SCHOOL, installment.key())).isInstanceOf(NotificationException.class);
        verify(reads, never()).markRead(anyLong(), anyLong(), anyString());
    }

    @Test
    void onlyActiveStudentReceivesExamAndNonRecipientSkipsCalendar() {
        when(iam.findActiveRoleCodes(VIEWER, SCHOOL)).thenReturn(Set.of("STUDENT"));
        when(academic.findMyEnrollment(VIEWER.value(), SCHOOL)).thenReturn(Optional.of(
                new AcademicFacade.EnrollmentInfo(new StudentId(STUDENT), SCHOOL, null, null, null)));
        var closingInstant = Instant.parse("2026-12-08T21:30:00Z");
        var examPageDate = LocalDate.of(2026, 12, 9);
        SchoolInfo school = mock(SchoolInfo.class);
        when(school.zoneId()).thenReturn(ZoneId.of("America/New_York"));
        when(schools.findSchool(new SchoolId(SCHOOL))).thenReturn(Optional.of(school));
        when(exams.deadlinesForStudent(eq(SCHOOL), eq(STUDENT), any(), eq(7))).thenReturn(
                List.of(new ExamFacade.ExamDeadline(5L, "آزمون", closingInstant, examPageDate)));
        when(schools.reminderRoleCodes(new SchoolId(SCHOOL))).thenReturn(Optional.of(Set.of("PARENT")));

        var page = inbox.list(SCHOOL, 0, 1);
        assertThat(page.items()).extracting(item -> item.type()).containsExactly(Type.EXAM);
        assertThat(page.items().getFirst().dueDate()).isEqualTo(examPageDate);
        verify(schools, never()).dueReminderEvents(any(), any());

        when(iam.findActiveRoleCodes(VIEWER, SCHOOL)).thenReturn(Set.of());
        assertThatThrownBy(() -> inbox.list(SCHOOL, 0, 1)).isInstanceOf(IamException.class);
    }

    @Test
    void eventDetailRechecksRecipientRolesAndUsesTheSameLinkAsTheFeed() {
        SchoolId school = new SchoolId(SCHOOL);
        LocalDate date = LocalDate.now(SchoolInfo.DEFAULT_ZONE).plusDays(1);
        String key = "EVENT-8-" + date;
        when(iam.findActiveRoleCodes(VIEWER, SCHOOL)).thenReturn(Set.of("PARENT"));
        when(schools.reminderRoleCodes(school)).thenReturn(Optional.of(Set.of("PARENT")));
        when(schools.dueReminderEvents(eq(school), any())).thenReturn(List.of(new ReminderEvent(8L, date, "رویداد", 2)));

        assertThat(inbox.event(SCHOOL, key)).isEqualTo(inbox.list(SCHOOL, 0, 1).items().getFirst());
        assertThat(inbox.event(SCHOOL, key).href()).isEqualTo("/notifications?event=" + key);

        when(schools.reminderRoleCodes(school)).thenReturn(Optional.of(Set.of("TEACHER")));
        assertThatThrownBy(() -> inbox.event(SCHOOL, key)).isInstanceOf(NotificationException.class);
        assertThat(inbox.list(SCHOOL, 0, 1).items()).isEmpty();
    }
}
