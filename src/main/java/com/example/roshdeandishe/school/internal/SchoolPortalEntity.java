package com.example.roshdeandishe.school.internal;

import com.example.roshdeandishe.school.SchoolPortalFacade.PortalSettings;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(schema = "school", name = "public_portals")
class SchoolPortalEntity {

    @Id
    private Long schoolId;

    @Column(nullable = false)
    private long revision;

    @Embedded
    @AttributeOverride(name = "introduction", column = @Column(name = "draft_introduction", nullable = false, length = 2000))
    @AttributeOverride(name = "address", column = @Column(name = "draft_address", length = 300))
    @AttributeOverride(name = "phone", column = @Column(name = "draft_phone", length = 40))
    @AttributeOverride(name = "officeHours", column = @Column(name = "draft_office_hours", length = 160))
    private SchoolPortalProfile draft;

    @Embedded
    @AttributeOverride(name = "introduction", column = @Column(name = "published_introduction", length = 2000))
    @AttributeOverride(name = "address", column = @Column(name = "published_address", length = 300))
    @AttributeOverride(name = "phone", column = @Column(name = "published_phone", length = 40))
    @AttributeOverride(name = "officeHours", column = @Column(name = "published_office_hours", length = 160))
    private SchoolPortalProfile published;

    private Instant publishedAt;

    protected SchoolPortalEntity() {
    }

    SchoolPortalEntity(Long schoolId) {
        this.schoolId = schoolId;
    }

    long revision() {
        return revision;
    }

    void saveDraft(SchoolPortalProfile profile) {
        if (!profile.equals(draft)) {
            draft = profile;
            revision++;
        }
    }

    void publish(Instant now) {
        if (!draft.equals(published)) {
            published = draft;
            publishedAt = now;
            revision++;
        }
    }

    void withdraw() {
        if (publishedAt != null) {
            published = null;
            publishedAt = null;
            revision++;
        }
    }

    PortalSettings settings(SchoolEntity school) {
        return new PortalSettings(school.getName(), school.getSlug(), revision, draft.toProfile(),
                publishedAt == null ? null : published.toProfile(), publishedAt);
    }
}
