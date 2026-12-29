package com.example.roshdeandishe.academic;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public interface DisciplinaryRecordsFacade {
    List<StaffRecord> list(Long schoolId, Long studentId, Long beforeId);

    List<StudentChoice> staffStudents(Long schoolId);

    StaffRecord create(Long schoolId, Long studentId, Incident incident);

    StaffRecord finalizeRecord(Long schoolId, Long recordId, Long expectedRevision);

    StaffRecord correct(Long schoolId, Long recordId, Long expectedRevision, Incident incident, String reason);

    List<Revision> revisions(Long schoolId, Long recordId, Long beforeRevision);

    List<FamilyRecord> finalizedForFamily(Long schoolId, Long studentId, Long beforeId);

    List<StudentChoice> familyStudents(Long schoolId);

    record Incident(LocalDate incidentDate, String title, String details) {}

    record StudentChoice(Long id, String name) {}

    record StaffRecord(Long id, Long studentId, LocalDate incidentDate, String title, String details,
                       long revision, Instant finalizedAt) {}

    record FamilyRecord(Long id, Long studentId, LocalDate incidentDate, String title, String details,
                        Instant finalizedAt) {}

    record Revision(long revision, LocalDate incidentDate, String title, String details, Instant finalizedAt,
                    Action action, Long actorUserId, Instant recordedAt, String reason, String actorName) {}

    enum Action {
        CREATED, FINALIZED, CORRECTED
    }
}
