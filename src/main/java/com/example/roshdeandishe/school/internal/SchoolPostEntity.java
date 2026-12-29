package com.example.roshdeandishe.school.internal;

import com.example.roshdeandishe.school.SchoolPostsFacade.Audience;
import com.example.roshdeandishe.school.SchoolPostsFacade.Kind;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.BatchSize;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(schema = "school", name = "posts")
@Getter
@NoArgsConstructor
class SchoolPostEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long schoolId;

    @Column(nullable = false)
    private Long authorUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Kind kind;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(nullable = false, length = 4000)
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private Audience audience;

    @ElementCollection
    @CollectionTable(schema = "school", name = "post_audience_roles", joinColumns = @JoinColumn(name = "post_id"))
    @Column(name = "role_code", nullable = false, length = 64)
    @BatchSize(size = 20)
    private Set<String> roleCodes = new HashSet<>();

    @Column(nullable = false)
    private Instant publishedAt;

    private Instant expiresAt;

    @Column(nullable = false)
    private boolean hasVideo;

    SchoolPostEntity(Long schoolId, Long authorUserId, Kind kind, String title, String body, Audience audience,
                     Set<String> roleCodes, Instant publishedAt, Instant expiresAt, boolean hasVideo) {
        this.schoolId = schoolId;
        this.authorUserId = authorUserId;
        this.kind = kind;
        this.title = title;
        this.body = body;
        this.audience = audience;
        this.roleCodes.addAll(roleCodes);
        this.publishedAt = publishedAt;
        this.expiresAt = expiresAt;
        this.hasVideo = hasVideo;
    }
}
