package com.example.roshdeandishe.school;

import java.time.Instant;
import java.util.List;

public interface SchoolPostsFacade {

    Page<Post> listForPublisher(Long schoolId, Kind kind, int page, String query);

    Page<MemberPost> listForMember(Long schoolId, Kind kind, int page, String query);

    List<AudienceRole> audienceRoles(Long schoolId);

    Post publish(Long schoolId, Kind kind, String title, String body, Audience audience, List<String> roleCodes,
                 String requestId, byte[] video);

    byte[] videoForMember(Long schoolId, Long postId);

    byte[] videoForPublisher(Long schoolId, Long postId);

    void withdraw(Long schoolId, Long postId);

    enum Kind { ANNOUNCEMENT, STORY }

    enum Audience { ALL, ROLES }

    record AudienceRole(String code, String displayName) {}

    record Page<T>(List<T> items, int page, boolean hasNext, Instant serverTime) {}

    record Post(Long id, Kind kind, String title, String body, Audience audience, List<String> roleCodes,
                Instant publishedAt, Instant expiresAt, boolean hasVideo) {}

    record MemberPost(Long id, Kind kind, String title, String body, Instant publishedAt, Instant expiresAt,
                      boolean hasVideo, String authorName) {}
}
