package com.example.roshdeandishe.notification.internal;

import com.example.roshdeandishe.academic.AcademicFacade;
import com.example.roshdeandishe.exam.ExamFacade;
import com.example.roshdeandishe.finance.FinanceFacade;
import com.example.roshdeandishe.finance.FinanceFacade.InstallmentInfo;
import com.example.roshdeandishe.finance.InvoiceStatus;
import com.example.roshdeandishe.finance.InstallmentStatus;
import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.iam.IamFacade.UserId;
import com.example.roshdeandishe.iam.shared.exception.IamError;
import com.example.roshdeandishe.iam.shared.exception.IamException;
import com.example.roshdeandishe.notification.NotificationInboxFacade;
import com.example.roshdeandishe.notification.shared.NotificationError;
import com.example.roshdeandishe.notification.shared.NotificationException;
import com.example.roshdeandishe.school.SchoolFacade;
import com.example.roshdeandishe.school.SchoolFacade.ReminderEvent;
import com.example.roshdeandishe.school.SchoolFacade.SchoolId;
import com.example.roshdeandishe.school.SchoolFacade.SchoolInfo;
import com.example.roshdeandishe.transportation.TransportationFacade;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.Temporal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
class NotificationInboxFacadeImpl implements NotificationInboxFacade {

    private static final int UPCOMING_DAYS = 7;
    private static final int RECENT_TRANSPORT_DAYS = 7;
    private static final int MAX_PAGE_SIZE = 50;

    private final IamFacade iam;
    private final AcademicFacade academic;
    private final ExamFacade exams;
    private final FinanceFacade finance;
    private final SchoolFacade schools;
    private final TransportationFacade transportation;
    private final NotificationReadRepository reads;

    NotificationInboxFacadeImpl(IamFacade iam, AcademicFacade academic, ExamFacade exams,
                                FinanceFacade finance, SchoolFacade schools, TransportationFacade transportation,
                                NotificationReadRepository reads) {
        this.iam = iam;
        this.academic = academic;
        this.exams = exams;
        this.finance = finance;
        this.schools = schools;
        this.transportation = transportation;
        this.reads = reads;
    }

    @Override
    public InboxPage list(Long schoolId, int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new NotificationException(new NotificationError.InvalidInboxPage());
        }
        UserId viewer = iam.currentUserId();
        List<Item> items = eligibleItems(schoolId, viewer, Instant.now());
        Set<String> read = reads.findReadKeys(schoolId, viewer.value(), items.stream().map(Item::key).toList());
        List<Item> rows = items.stream().skip((long) page * size).limit(size)
                .map(item -> read.contains(item.key()) ? item.asRead() : item).toList();
        return new InboxPage(rows, items.size() - read.size(), items.size());
    }

    @Override
    public Item detail(Long schoolId, String key) {
        UserId viewer = iam.currentUserId();
        Set<String> roles = activeRoles(schoolId, viewer);
        SchoolId school = new SchoolId(schoolId);
        ZoneId zone = zoneOf(school);
        LocalDate today = LocalDate.now(zone);
        List<Item> candidates;
        if (key.startsWith(Type.TRANSPORT.name() + "-")) {
            candidates = roles.contains("PARENT")
                    ? transportItems(schoolId, viewer, wardNames(schoolId, viewer), today, zone) : List.of();
        } else {
            candidates = eligibleEvents(school, roles, today);
        }
        Item item = candidates.stream()
                .filter(candidate -> candidate.key().equals(key))
                .findFirst().orElseThrow(() -> new NotificationException(new NotificationError.InboxItemNotFound()));
        return reads.findReadKeys(schoolId, viewer.value(), List.of(key)).contains(key) ? item.asRead() : item;
    }

    @Override
    @Transactional
    public void markRead(Long schoolId, String key) {
        UserId viewer = iam.currentUserId();
        boolean eligible = eligibleItems(schoolId, viewer, Instant.now()).stream()
                .anyMatch(item -> item.key().equals(key));
        if (!eligible) {
            throw new NotificationException(new NotificationError.InboxItemNotFound());
        }
        reads.markRead(schoolId, viewer.value(), key);
    }

    private List<Item> eligibleItems(Long schoolId, UserId viewer, Instant now) {
        Set<String> roles = activeRoles(schoolId, viewer);
        SchoolId school = new SchoolId(schoolId);
        ZoneId zone = zoneOf(school);
        LocalDate today = now.atZone(zone).toLocalDate();
        LocalDate through = today.plusDays(UPCOMING_DAYS);
        List<Item> items = new ArrayList<>();
        Map<Long, String> tuitionSubjects = new LinkedHashMap<>();

        if (roles.contains("STUDENT")) {
            academic.findMyEnrollment(viewer.value(), schoolId).ifPresent(enrollment -> {
                Long studentId = enrollment.studentId().value();
                tuitionSubjects.put(studentId, "");
                exams.deadlinesForStudent(schoolId, studentId, now, UPCOMING_DAYS).forEach(exam ->
                        items.add(item(Type.EXAM, exam.id(), exam.closesAt(), exam.title(),
                                exam.closesOn(), false, "/my-exams")));
            });
        }
        if (roles.contains("PARENT")) {
            Map<Long, String> wards = wardNames(schoolId, viewer);
            wards.forEach((studentId, name) -> tuitionSubjects.putIfAbsent(studentId, subjectSuffix(name)));
            items.addAll(transportItems(schoolId, viewer, wards, today, zone));
        }
        addTuitionItems(schoolId, tuitionSubjects, zone, through, items);

        items.addAll(eligibleEvents(school, roles, today));
        return items.stream().distinct().sorted(Comparator.comparing(Item::overdue)
                .thenComparing(Item::dueDate).thenComparing(Item::key)).toList();
    }

    private Map<Long, String> wardNames(long schoolId, UserId viewer) {
        Map<Long, String> wards = new LinkedHashMap<>();
        for (var ward : academic.listWards(viewer.value(), schoolId)) {
            String name = Optional.ofNullable(ward.userId()).map(UserId::new).flatMap(iam::findUser)
                    .map(IamFacade.UserProfile::fullName).orElse("");
            wards.put(ward.id().value(), name);
        }
        return wards;
    }

    private List<Item> transportItems(long schoolId, UserId viewer, Map<Long, String> wards,
                                      LocalDate today, ZoneId zone) {
        if (wards.isEmpty()) {
            return List.of();
        }
        Instant since = today.minusDays(RECENT_TRANSPORT_DAYS).atStartOfDay(zone).toInstant();
        return transportation.guardianAlerts(schoolId, viewer.value(), since).stream()
                .filter(alert -> wards.containsKey(alert.studentId()))
                .map(alert -> transportItem(alert, wards.get(alert.studentId())))
                .toList();
    }

    private static Item transportItem(TransportationFacade.Alert alert, String name) {
        String action = switch (alert.kind()) {
            case BOARDING -> "سوار شدن به سرویس";
            case DROP_OFF -> "پیاده شدن از سرویس";
        };
        String status = alert.voided() ? "لغو ثبت " : alert.corrected() ? "اصلاح ثبت " : "ثبت ";
        String key = Type.TRANSPORT.name() + "-" + alert.id();
        return new Item(key, Type.TRANSPORT, status + action + subjectSuffix(name), alert.tripDate(), false, false,
                "/notifications?event=" + key);
    }

    private static String subjectSuffix(String name) {
        return name.isBlank() ? "" : " — " + name;
    }

    private Set<String> activeRoles(Long schoolId, UserId viewer) {
        Set<String> roles = iam.findActiveRoleCodes(viewer, schoolId);
        if (roles.isEmpty()) {
            throw new IamException(new IamError.MembershipNotFound(viewer.value(), schoolId));
        }
        return roles;
    }

    private ZoneId zoneOf(SchoolId school) {
        return schools.findSchool(school).map(SchoolInfo::zoneId).orElse(SchoolInfo.DEFAULT_ZONE);
    }

    private List<Item> eligibleEvents(SchoolId school, Set<String> roles, LocalDate today) {
        Optional<Set<String>> reminderRoles = schools.reminderRoleCodes(school);
        if (reminderRoles.isPresent() && roles.stream().noneMatch(reminderRoles.get()::contains)) {
            return List.of();
        }
        return schools.dueReminderEvents(school, today).stream().map(NotificationInboxFacadeImpl::eventItem).toList();
    }

    private void addTuitionItems(Long schoolId, Map<Long, String> tuitionSubjects, ZoneId zone,
                                 LocalDate through, List<Item> items) {
        if (tuitionSubjects.isEmpty()) {
            return;
        }
        var invoices = finance.listInvoicesForStudents(schoolId, List.copyOf(tuitionSubjects.keySet())).stream()
                .filter(invoice -> invoice.status() != InvoiceStatus.PAID).toList();
        if (invoices.isEmpty()) {
            return;
        }
        var plans = finance.listInstallmentsForInvoices(schoolId, invoices.stream().map(FinanceFacade.InvoiceInfo::id).toList());
        for (var invoice : invoices) {
            List<InstallmentInfo> plan = plans.getOrDefault(invoice.id(), List.of());
            String subject = tuitionSubjects.get(invoice.studentId());
            if (plan.isEmpty() && invoice.dueDate() != null) {
                LocalDate dueDate = invoice.dueDate().atZone(zone).toLocalDate();
                if (!dueDate.isAfter(through)) {
                    items.add(item(Type.INVOICE, invoice.id(), invoice.dueDate(), "سررسید شهریه" + subject,
                            dueDate, invoice.status() == InvoiceStatus.OVERDUE, "/my-invoices"));
                }
            }
            for (InstallmentInfo installment : plan) {
                LocalDate dueDate = installment.dueDate();
                if (installment.status() != InstallmentStatus.PAID && dueDate != null && !dueDate.isAfter(through)) {
                    items.add(item(Type.INSTALLMENT, installment.id(), dueDate,
                            "سررسید قسط شهریه (" + installment.seq() + ")" + subject, dueDate,
                            installment.status() == InstallmentStatus.OVERDUE, "/my-invoices"));
                }
            }
        }
    }

    private static Item eventItem(ReminderEvent event) {
        String key = itemKey(Type.EVENT, event.id(), event.day());
        return new Item(key, Type.EVENT, event.title(), event.day(), false, false, "/notifications?event=" + key);
    }

    private static Item item(Type type, Long id, Temporal deadline, String title,
                             LocalDate dueDate, boolean overdue, String href) {
        return new Item(itemKey(type, id, deadline), type, title, dueDate, overdue, false, href);
    }

    private static String itemKey(Type type, Long id, Temporal deadline) {
        return type.name() + "-" + id + "-" + deadline.toString().replace(":", "");
    }
}
