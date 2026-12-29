package com.example.roshdeandishe.web.model;

import com.example.roshdeandishe.studentview.StudentSummary;

/** «خلاصهٔ من» دانش‌آموز در یک مدرسه. */
public record OwnSummaryRow(Long schoolId, String schoolName, StudentSummary summary) {
}
