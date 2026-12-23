package com.example.roshdeandishe.school.internal;

import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.iam.IamFacade.UserId;
import com.example.roshdeandishe.iam.shared.exception.IamError;
import com.example.roshdeandishe.iam.shared.exception.IamException;
import com.example.roshdeandishe.school.SchoolFacade.SchoolId;
import com.example.roshdeandishe.school.SchoolFacade.SchoolStatus;
import com.example.roshdeandishe.school.SchoolPortalFacade;
import com.example.roshdeandishe.school.shared.SchoolPortalError;
import com.example.roshdeandishe.school.shared.SchoolPortalException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

@Service
class SchoolPortalFacadeImpl implements SchoolPortalFacade {

    private final IamFacade iam;
    private final SchoolRepository schools;
    private final SchoolPortalRepository portals;

    SchoolPortalFacadeImpl(IamFacade iam, SchoolRepository schools, SchoolPortalRepository portals) {
        this.iam = iam;
        this.schools = schools;
        this.portals = portals;
    }

    @Override
    @Transactional(readOnly = true)
    public PortalSettings settings(SchoolId schoolId, UserId administrator) {
        requireSchoolAdmin(schoolId, administrator);
        SchoolEntity school = requireActiveSchool(schools.findById(schoolId.value()));
        return portals.findById(schoolId.value())
                .map(portal -> portal.settings(school))
                .orElseGet(() -> emptySettings(school));
    }

    @Override
    @Transactional
    public PortalSettings saveDraft(SchoolId schoolId, UserId administrator, long expectedRevision, Profile draft) {
        SchoolEntity school = lockActiveSchool(schoolId, administrator);
        SchoolPortalEntity portal = portals.findById(schoolId.value())
                .orElseGet(() -> new SchoolPortalEntity(schoolId.value()));
        requireRevision(portal.revision(), expectedRevision);
        portal.saveDraft(validatedProfile(draft));
        return portals.save(portal).settings(school);
    }

    @Override
    @Transactional
    public PortalSettings publish(SchoolId schoolId, UserId administrator, long expectedRevision) {
        SchoolEntity school = lockActiveSchool(schoolId, administrator);
        if (school.getSlug() == null) {
            throw new SchoolPortalException(new SchoolPortalError.SlugRequired());
        }
        SchoolPortalEntity portal = portals.findById(schoolId.value())
                .orElseThrow(() -> new SchoolPortalException(new SchoolPortalError.DraftRequired()));
        requireRevision(portal.revision(), expectedRevision);
        portal.publish(Instant.now());
        return portal.settings(school);
    }

    @Override
    @Transactional
    public PortalSettings withdraw(SchoolId schoolId, UserId administrator, long expectedRevision) {
        SchoolEntity school = lockActiveSchool(schoolId, administrator);
        Optional<SchoolPortalEntity> portal = portals.findById(schoolId.value());
        requireRevision(portal.map(SchoolPortalEntity::revision).orElse(0L), expectedRevision);
        return portal.map(current -> {
            current.withdraw();
            return current.settings(school);
        }).orElseGet(() -> emptySettings(school));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Profile> findPublishedProfile(SchoolId schoolId) {
        return portals.findPublishedProfile(schoolId.value(), SchoolStatus.ACTIVE)
                .map(SchoolPortalProfile::toProfile);
    }

    private SchoolEntity lockActiveSchool(SchoolId schoolId, UserId administrator) {
        requireSchoolAdmin(schoolId, administrator);
        return requireActiveSchool(portals.lockSchool(schoolId.value()));
    }

    private void requireSchoolAdmin(SchoolId schoolId, UserId administrator) {
        if (!iam.isUserActive(administrator)
                || !iam.findActiveRoleCodes(administrator, schoolId.value()).contains("SCHOOL_ADMIN")) {
            throw new IamException(new IamError.PermissionDenied("SCHOOL_PORTAL_MANAGE", schoolId.value(),
                    "مدیریت صفحهٔ عمومی در اختیار مدیران فعال همین مدرسه است."));
        }
    }

    private static SchoolEntity requireActiveSchool(Optional<SchoolEntity> school) {
        return school.filter(entity -> entity.getStatus() == SchoolStatus.ACTIVE)
                .orElseThrow(() -> new SchoolPortalException(new SchoolPortalError.SchoolUnavailable()));
    }

    private static PortalSettings emptySettings(SchoolEntity school) {
        return new PortalSettings(school.getName(), school.getSlug(), 0, null, null, null);
    }

    private static void requireRevision(long actual, long expected) {
        if (actual != expected) {
            throw new SchoolPortalException(new SchoolPortalError.RevisionChanged());
        }
    }

    private static SchoolPortalProfile validatedProfile(Profile profile) {
        String introduction = normalized(profile.introduction(), "introduction", "معرفی مدرسه", 2000);
        if (introduction == null) {
            throw new SchoolPortalException(new SchoolPortalError.InvalidInput("introduction", "معرفی مدرسه را وارد کنید."));
        }
        return new SchoolPortalProfile(introduction,
                normalized(profile.address(), "address", "نشانی", 300),
                normalized(profile.phone(), "phone", "تلفن عمومی", 40),
                normalized(profile.officeHours(), "officeHours", "ساعات پاسخ‌گویی", 160));
    }

    private static String normalized(String value, String field, String label, int limit) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.strip();
        if (normalized.length() > limit || normalized.indexOf('\0') >= 0) {
            throw new SchoolPortalException(new SchoolPortalError.InvalidInput(field, label + " را کوتاه یا اصلاح کنید."));
        }
        return normalized;
    }
}
