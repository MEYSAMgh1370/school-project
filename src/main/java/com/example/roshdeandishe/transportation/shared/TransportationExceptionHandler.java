package com.example.roshdeandishe.transportation.shared;

import com.example.roshdeandishe.platform.ProblemDetailFactory;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Component("transportationExceptionHandler")
@Order(0)
public class TransportationExceptionHandler {
    @ExceptionHandler(TransportationException.class)
    public ProblemDetail handle(TransportationException exception) {
        return switch (exception.error()) {
            case TransportationError.Invalid invalid -> ProblemDetailFactory.problem(HttpStatus.BAD_REQUEST,
                    "invalid-transport-check-in", "درخواست ثبت سرویس نامعتبر است", invalid.detail());
            case TransportationError.NotFound ignored -> ProblemDetailFactory.problem(HttpStatus.NOT_FOUND,
                    "transport-check-in-not-found", "ثبت سرویس یافت نشد", "این دانش‌آموز یا ثبت سرویس در دسترس نیست.");
            case TransportationError.AlreadyRecorded ignored -> ProblemDetailFactory.problem(HttpStatus.CONFLICT,
                    "transport-check-in-already-recorded", "ورود یا خروج قبلاً ثبت شده است",
                    "برای تغییر زمان از اصلاح ثبت سرویس استفاده کنید.");
            case TransportationError.Stale ignored -> ProblemDetailFactory.problem(HttpStatus.CONFLICT,
                    "transport-check-in-stale", "ثبت سرویس تغییر کرده است",
                    "آخرین نسخهٔ ثبت سرویس را بررسی کنید و دوباره اقدام کنید.");
        };
    }
}
