package com.example.roshdeandishe.academic.shared;

import com.example.roshdeandishe.platform.ProblemDetailFactory;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Component("counselingExceptionHandler")
@Order(0)
public class CounselingExceptionHandler {
    @ExceptionHandler(CounselingException.class)
    public ProblemDetail handle(CounselingException exception) {
        return switch (exception.error()) {
            case CounselingError.Invalid invalid -> ProblemDetailFactory.problem(HttpStatus.BAD_REQUEST,
                    "invalid-counseling-request", "درخواست مشاوره نامعتبر است", invalid.detail());
            case CounselingError.NotFound ignored -> ProblemDetailFactory.problem(HttpStatus.NOT_FOUND,
                    "counseling-appointment-not-found", "جلسه یافت نشد", "این جلسهٔ مشاوره در دسترس نیست.");
            case CounselingError.Overlap ignored -> ProblemDetailFactory.problem(HttpStatus.CONFLICT,
                    "counseling-appointment-overlap", "زمان جلسه تداخل دارد",
                    "دانش‌آموز یا مشاور در این بازه جلسهٔ دیگری دارد.");
            case CounselingError.Canceled ignored -> ProblemDetailFactory.problem(HttpStatus.CONFLICT,
                    "counseling-appointment-canceled", "جلسه لغو شده است", "این جلسهٔ مشاوره لغو شده است.");
            case CounselingError.Stale ignored -> ProblemDetailFactory.problem(HttpStatus.CONFLICT,
                    "counseling-appointment-stale", "اطلاعات جلسه تغییر کرده است",
                    "جزئیات تازهٔ جلسه را بررسی کنید و سپس دوباره اقدام کنید.");
        };
    }
}
