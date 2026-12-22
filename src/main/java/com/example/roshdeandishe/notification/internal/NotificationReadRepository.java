package com.example.roshdeandishe.notification.internal;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;

@Repository
class NotificationReadRepository {

    private final JdbcClient jdbc;

    NotificationReadRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Set<String> findReadKeys(long schoolId, long userId, List<String> keys) {
        if (keys.isEmpty()) {
            return Set.of();
        }
        return jdbc.sql("""
                select item_key from bale.notification_reads
                where school_id = :schoolId and user_id = :userId and item_key in (:keys)
                """)
                .param("schoolId", schoolId).param("userId", userId).param("keys", keys)
                .query(String.class).set();
    }

    void markRead(long schoolId, long userId, String key) {
        jdbc.sql("""
                insert into bale.notification_reads (school_id, user_id, item_key)
                values (:schoolId, :userId, :key) on conflict do nothing
                """)
                .param("schoolId", schoolId).param("userId", userId).param("key", key)
                .update();
    }
}
