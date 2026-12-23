package com.example.roshdeandishe.web.model;

import com.example.roshdeandishe.school.SchoolPortalFacade.Profile;

public record SchoolEntryModel(Long schoolId, String schoolName, boolean authenticated, Profile profile) {

    public boolean found() {
        return schoolId != null;
    }
}
