package com.example.roshdeandishe.web.model;

public record SchoolEntryRow(Long schoolId, String schoolName, String slug) {

    public boolean hasSlug() {
        return slug != null && !slug.isBlank();
    }
}
