package com.example.roshdeandishe.academic.internal;

import com.example.roshdeandishe.academic.DisciplinaryRecordsFacade.Action;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "disciplinary_record_revisions", schema = "academic")
@Immutable
@Getter
@NoArgsConstructor
class DisciplinaryRevisionEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long schoolId;

    @Column(nullable = false)
    private Long recordId;

    @Column(nullable = false)
    private long revision;

    @Column(nullable = false)
    private LocalDate incidentDate;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, length = 4000)
    private String details;

    private Instant finalizedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Action action;

    @Column(nullable = false)
    private Long actorUserId;

    @Column(nullable = false)
    private Instant recordedAt;

    @Column(length = 1000)
    private String reason;

    DisciplinaryRevisionEntity(DisciplinaryRecordEntity record, Action action, Long actorUserId,
                               Instant recordedAt, String reason) {
        schoolId = record.getSchoolId();
        recordId = record.getId();
        revision = record.getRevision();
        incidentDate = record.getIncidentDate();
        title = record.getTitle();
        details = record.getDetails();
        finalizedAt = record.getFinalizedAt();
        this.action = action;
        this.actorUserId = actorUserId;
        this.recordedAt = recordedAt;
        this.reason = reason;
    }
}
