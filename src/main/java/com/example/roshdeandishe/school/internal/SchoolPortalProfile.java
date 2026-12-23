package com.example.roshdeandishe.school.internal;

import com.example.roshdeandishe.school.SchoolPortalFacade.Profile;
import jakarta.persistence.Embeddable;

@Embeddable
record SchoolPortalProfile(String introduction, String address, String phone, String officeHours) {

    SchoolPortalProfile(Profile profile) {
        this(profile.introduction(), profile.address(), profile.phone(), profile.officeHours());
    }

    Profile toProfile() {
        return new Profile(introduction, address, phone, officeHours);
    }
}
