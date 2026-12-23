package com.example.roshdeandishe.school.shared;

import com.example.roshdeandishe.platform.ProblemDetailFactory;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Component("schoolPortalExceptionHandler")
@Order(0)
public class SchoolPortalExceptionHandler {

    @ExceptionHandler(SchoolPortalException.class)
    public ProblemDetail handle(SchoolPortalException exception) {
        return switch (exception.error()) {
            case SchoolPortalError.InvalidInput error -> {
                ProblemDetail problem = ProblemDetailFactory.problem(HttpStatus.BAD_REQUEST, "invalid-school-portal",
                        "اطلاعات صفحهٔ عمومی نامعتبر است", error.detail());
                problem.setProperty("field", error.field());
                yield problem;
            }
            case SchoolPortalError.RevisionChanged ignored -> ProblemDetailFactory.problem(HttpStatus.CONFLICT,
                    "portal-revision-changed", "اطلاعات صفحه تغییر کرده است",
                    "شخص دیگری اطلاعات صفحه را تغییر داده است. نسخهٔ ذخیره‌شده را دوباره بارگیری کنید.");
            case SchoolPortalError.DraftRequired ignored -> ProblemDetailFactory.problem(HttpStatus.CONFLICT,
                    "portal-draft-required", "پیش‌نویس لازم است", "ابتدا معرفی مدرسه را به‌صورت پیش‌نویس ذخیره کنید.");
            case SchoolPortalError.SlugRequired ignored -> ProblemDetailFactory.problem(HttpStatus.CONFLICT,
                    "portal-slug-required", "نشانی عمومی مدرسه لازم است", "برای انتشار، مدرسه باید نشانی ورود داشته باشد.");
            case SchoolPortalError.SchoolUnavailable ignored -> ProblemDetailFactory.problem(HttpStatus.NOT_FOUND,
                    "portal-school-unavailable", "مدرسه در دسترس نیست", "صفحهٔ عمومی فقط برای مدرسهٔ فعال در دسترس است.");
        };
    }
}
