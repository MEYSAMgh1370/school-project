package com.example.roshdeandishe.school.shared;

import com.example.roshdeandishe.platform.ProblemDetailFactory;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Component("surveyExceptionHandler")
@Order(0)
public class SurveyExceptionHandler {

    @ExceptionHandler(SurveyException.class)
    public ProblemDetail handle(SurveyException exception) {
        return switch (exception.error()) {
            case SurveyError.InvalidInput error -> {
                ProblemDetail problem = ProblemDetailFactory.problem(HttpStatus.BAD_REQUEST, "invalid-survey",
                        "اطلاعات نظرسنجی نامعتبر است", error.detail());
                problem.setProperty("field", error.field());
                yield problem;
            }
            case SurveyError.NotFound ignored -> ProblemDetailFactory.problem(HttpStatus.NOT_FOUND,
                    "survey-not-found", "نظرسنجی پیدا نشد", "نظرسنجی در دسترس نیست.");
            case SurveyError.Closed ignored -> ProblemDetailFactory.problem(HttpStatus.CONFLICT,
                    "survey-closed", "نظرسنجی بسته است", "مهلت ثبت پاسخ به این نظرسنجی پایان یافته است.");
            case SurveyError.AlreadyVoted ignored -> ProblemDetailFactory.problem(HttpStatus.CONFLICT,
                    "survey-already-voted", "پاسخ پیش‌تر ثبت شده است", "برای هر نظرسنجی فقط یک پاسخ ثبت می‌شود.");
            case SurveyError.AlreadyReported ignored -> ProblemDetailFactory.problem(HttpStatus.CONFLICT,
                    "survey-already-reported", "گزارش پیش‌تر ثبت شده است", "برای هر نظرسنجی فقط یک گزارش ثبت می‌شود.");
        };
    }
}
