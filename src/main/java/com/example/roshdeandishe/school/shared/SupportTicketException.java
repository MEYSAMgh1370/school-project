package com.example.roshdeandishe.school.shared;

public class SupportTicketException extends RuntimeException {

    private final SupportTicketError error;

    public SupportTicketException(SupportTicketError error) {
        super(switch (error) {
            case SupportTicketError.InvalidInput input -> input.detail();
            case SupportTicketError.NotFound ignored -> "درخواست پشتیبانی در دسترس نیست.";
            case SupportTicketError.Closed ignored -> "این درخواست پشتیبانی بسته شده است.";
        });
        this.error = error;
    }

    public SupportTicketError error() {
        return error;
    }
}
