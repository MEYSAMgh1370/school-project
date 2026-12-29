package com.example.roshdeandishe.academic;

import java.time.Instant;
import java.util.List;

public interface ExtraClassFacade {
    Page list(long schoolId, int page, Period period);
    Choices choices(long schoolId);
    Session get(long schoolId, long id);
    Session create(long schoolId, Long classId, Long teacherUserId, String title, Instant startsAt, Instant endsAt);
    Session cancel(long schoolId, long id);
    Page myList(long schoolId, int page, Period period);
    Session myGet(long schoolId, long id);

    record Session(long id, long classId, String className, long teacherUserId, String teacherName,
                   String title, Instant startsAt, Instant endsAt, Instant canceledAt) {}

    record Page(List<Session> items, int page, boolean hasNext, String timeZone) {}

    record Choice(long id, String name) {}

    record Choices(List<Choice> classes, List<Choice> teachers) {}

    enum Period { UPCOMING, HISTORY }
}
