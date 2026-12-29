package com.example.roshdeandishe.notification;

import java.time.LocalDate;
import java.util.List;

/** Live school notifications for the authenticated account. */
public interface NotificationInboxFacade {

    InboxPage list(Long schoolId, int page, int size);

    Item detail(Long schoolId, String key);

    void markRead(Long schoolId, String key);

    enum Type { EXAM, INVOICE, INSTALLMENT, EVENT, TRANSPORT }

    record Item(String key, Type type, String title, LocalDate dueDate, boolean overdue, boolean read, String href) {

        public Item asRead() {
            return new Item(key, type, title, dueDate, overdue, true, href);
        }
    }

    record InboxPage(List<Item> items, int unreadCount, int total) {
    }
}
