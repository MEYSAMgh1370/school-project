package com.example.roshdeandishe.school.dto.request;

public record SaveSchoolPortalRequest(Long expectedRevision, String introduction, String address,
                                      String phone, String officeHours) {
}
