package com.example.roshdeandishe.transportation;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public interface TransportationFacade {

    Choices choices(long schoolId);

    Page list(long schoolId, LocalDate tripDate, int page);

    CheckIn get(long schoolId, CheckInKey key);

    List<CheckIn> history(long schoolId, CheckInKey key);

    CheckIn record(long schoolId, CheckInKey key, Instant occurredAt);

    CheckIn correct(long schoolId, CheckInKey key, Integer expectedRevision, Instant occurredAt, String reason);

    List<Alert> guardianAlerts(long schoolId, long guardianUserId, Instant since);

    enum Kind { BOARDING, DROP_OFF }

    record StudentChoice(long id, String name) {}

    record Choices(String timeZone, List<StudentChoice> students) {}

    record CheckInKey(long studentId, LocalDate tripDate, Kind kind) {}

    record CheckIn(long id, long studentId, LocalDate tripDate, Kind kind, int revision, Instant occurredAt,
                   long actorUserId, Instant recordedAt, String reason) {}

    record Page(List<CheckIn> items, int page, boolean hasNext) {}

    record Alert(long id, long studentId, LocalDate tripDate, Kind kind, boolean corrected, boolean voided) {}
}
