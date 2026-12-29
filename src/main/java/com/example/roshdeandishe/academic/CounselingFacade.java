package com.example.roshdeandishe.academic;

import java.time.Instant;
import java.util.List;

public interface CounselingFacade {
    Page<Appointment> schoolSchedule(long schoolId, int page, SchedulePeriod period);
    Page<Appointment> mySchedule(long schoolId, int page, SchedulePeriod period);
    Page<Appointment> assignedSchedule(long schoolId, int page, SchedulePeriod period);
    Appointment scheduledAppointment(long schoolId, long appointmentId);
    BookingChoices bookingChoices(long schoolId);
    Appointment book(long schoolId, Long studentId, Long counselorUserId, Instant startsAt, Instant endsAt);
    Appointment reschedule(long schoolId, long appointmentId, Instant startsAt, Instant endsAt, Long expectedRevision);
    Appointment cancel(long schoolId, long appointmentId, Long expectedRevision);
    Page<Note> notes(long schoolId, long appointmentId, int page);
    Note addNote(long schoolId, long appointmentId, String body);

    record Page<T>(List<T> items, int page, boolean hasNext) {}
    record Appointment(long id, long studentId, long counselorUserId, Instant startsAt, Instant endsAt,
                       Instant canceledAt, String studentName, String counselorName, long revision) {}
    enum SchedulePeriod { UPCOMING, HISTORY }
    record BookingChoices(List<Choice> students, List<Choice> counselors) {}
    record Choice(long id, String name) {}
    record Note(long id, String body, Instant createdAt) {}
}
