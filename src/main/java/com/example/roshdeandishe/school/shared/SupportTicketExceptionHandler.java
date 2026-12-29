package com.example.roshdeandishe.school.shared;

import com.example.roshdeandishe.platform.ProblemDetailFactory;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Component("supportTicketExceptionHandler")
@Order(0)
public class SupportTicketExceptionHandler {

    @ExceptionHandler(SupportTicketException.class)
    public ProblemDetail handle(SupportTicketException exception) {
        return switch (exception.error()) {
            case SupportTicketError.InvalidInput error -> {
                ProblemDetail problem = ProblemDetailFactory.problem(HttpStatus.BAD_REQUEST, "invalid-support-ticket",
                        "اطلاعات درخواست نامعتبر است", error.detail());
                problem.setProperty("field", error.field());
                yield problem;
            }
            case SupportTicketError.NotFound ignored -> ProblemDetailFactory.problem(HttpStatus.NOT_FOUND,
                    "support-ticket-not-found", "درخواست پشتیبانی پیدا نشد", exception.getMessage());
            case SupportTicketError.Closed ignored -> ProblemDetailFactory.problem(HttpStatus.CONFLICT,
                    "support-ticket-closed", "درخواست پشتیبانی بسته است", exception.getMessage());
        };
    }
}
