package com.example.roshdeandishe.academic.shared;

import com.example.roshdeandishe.platform.ProblemDetailFactory;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Component("extraClassExceptionHandler")
@Order(0)
public class ExtraClassExceptionHandler {
    @ExceptionHandler(ExtraClassException.class)
    public ProblemDetail handle(ExtraClassException exception) {
        return switch (exception.error()) {
            case ExtraClassError.Invalid invalid -> ProblemDetailFactory.problem(HttpStatus.BAD_REQUEST,
                    "invalid-extra-class", "درخواست کلاس تکمیلی نامعتبر است", invalid.detail());
            case ExtraClassError.NotFound ignored -> ProblemDetailFactory.problem(HttpStatus.NOT_FOUND,
                    "extra-class-not-found", "کلاس تکمیلی یافت نشد", "این کلاس تکمیلی در دسترس نیست.");
            case ExtraClassError.Overlap ignored -> ProblemDetailFactory.problem(HttpStatus.CONFLICT,
                    "extra-class-overlap", "زمان کلاس تکمیلی تداخل دارد",
                    "کلاس یا معلم در این بازه یک جلسهٔ تکمیلی دیگر دارد.");
        };
    }
}
