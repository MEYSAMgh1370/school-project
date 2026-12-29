package com.example.roshdeandishe.school.dto.request;

import java.util.List;

public record SurveyPublishRequest(String question, List<String> options, List<String> roleCodes) {}
