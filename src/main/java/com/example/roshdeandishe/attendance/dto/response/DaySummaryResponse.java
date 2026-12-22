package com.example.roshdeandishe.attendance.dto.response;

import com.example.roshdeandishe.attendance.AttendanceFacade.DaySummary;

import java.time.LocalDate;

/** A missing percentage means no recorded denominator. A missing class total means historical coverage is unknown. */
public record DaySummaryResponse(LocalDate day, boolean schoolDay, int absent, int excusedAbsent, int expected,
                                 Integer presentPercent, int classesTaken, Integer classesTotal) {

    public static DaySummaryResponse from(DaySummary s) {
        return new DaySummaryResponse(s.day(), s.schoolDay(), s.absent(), s.excusedAbsent(), s.expected(),
                s.presentPercent(), s.classesTaken(), s.classesTotal());
    }
}
