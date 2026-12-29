package com.example.roshdeandishe.notification.controller;

import com.example.roshdeandishe.notification.NotificationInboxFacade;
import com.example.roshdeandishe.notification.NotificationInboxFacade.InboxPage;
import com.example.roshdeandishe.notification.NotificationInboxFacade.Item;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Self-service scope comes from the path school and the account's active memberships. */
@RestController
@RequestMapping("/api/me/schools/{schoolId}/notifications")
public class NotificationInboxController {

    private final NotificationInboxFacade inbox;

    public NotificationInboxController(NotificationInboxFacade inbox) {
        this.inbox = inbox;
    }

    @GetMapping
    public InboxPage list(@PathVariable Long schoolId,
                          @RequestParam(defaultValue = "0") int page,
                          @RequestParam(defaultValue = "20") int size) {
        return inbox.list(schoolId, page, size);
    }

    @GetMapping("/{key}")
    public Item detail(@PathVariable Long schoolId, @PathVariable String key) {
        return inbox.detail(schoolId, key);
    }

    @PutMapping("/{key}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(@PathVariable Long schoolId, @PathVariable String key) {
        inbox.markRead(schoolId, key);
    }
}
