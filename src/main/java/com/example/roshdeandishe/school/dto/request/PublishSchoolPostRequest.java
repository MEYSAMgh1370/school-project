package com.example.roshdeandishe.school.dto.request;

import com.example.roshdeandishe.school.SchoolPostsFacade.Audience;
import com.example.roshdeandishe.school.SchoolPostsFacade.Kind;

import java.util.List;

public record PublishSchoolPostRequest(Kind kind, String title, String body, Audience audience,
                                       List<String> roleCodes, String requestId) {}
