package com.example.roshdeandishe.school;

import com.example.roshdeandishe.iam.IamFacade.UserId;
import com.example.roshdeandishe.school.SchoolFacade.SchoolId;

import java.time.Instant;
import java.util.Optional;

public interface SchoolPortalFacade {

    PortalSettings settings(SchoolId schoolId, UserId administrator);

    PortalSettings saveDraft(SchoolId schoolId, UserId administrator, long expectedRevision, Profile draft);

    PortalSettings publish(SchoolId schoolId, UserId administrator, long expectedRevision);

    PortalSettings withdraw(SchoolId schoolId, UserId administrator, long expectedRevision);

    Optional<Profile> findPublishedProfile(SchoolId schoolId);

    record Profile(String introduction, String address, String phone, String officeHours) {
    }

    record PortalSettings(String schoolName, String slug, long revision, Profile draft, Profile published,
                          Instant publishedAt) {
    }
}
