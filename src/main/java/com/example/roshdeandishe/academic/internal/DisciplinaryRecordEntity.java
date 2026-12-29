package com.example.roshdeandishe.academic.internal;

import com.example.roshdeandishe.academic.DisciplinaryRecordsFacade.Incident;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "disciplinary_records", schema = "academic")
@Getter
@NoArgsConstructor
class DisciplinaryRecordEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Long schoolId;

    @Column(nullable = false, updatable = false)
    private Long studentId;

    @Column(nullable = false)
    private LocalDate incidentDate;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, length = 4000)
    private String details;

    @Column(nullable = false)
    private long revision;

    private Instant finalizedAt;

    DisciplinaryRecordEntity(Long schoolId, Long studentId, Incident incident) {
        this.schoolId = schoolId;
        this.studentId = studentId;
        correct(incident);
    }

    void finalizeAt(Instant now) {
        finalizedAt = now;
        revision++;
    }

    void correct(Incident incident) {
        incidentDate = incident.incidentDate();
        title = incident.title();
        details = incident.details();
        revision++;
    }
}
