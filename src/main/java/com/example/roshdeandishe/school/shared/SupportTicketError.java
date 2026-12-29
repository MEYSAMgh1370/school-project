package com.example.roshdeandishe.school.shared;

public sealed interface SupportTicketError {

    record InvalidInput(String field, String detail) implements SupportTicketError {}

    record NotFound() implements SupportTicketError {}

    record Closed() implements SupportTicketError {}
}
