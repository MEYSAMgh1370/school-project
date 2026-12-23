package com.example.roshdeandishe.school.internal;

import com.example.roshdeandishe.school.SchoolPostsFacade.Audience;
import com.example.roshdeandishe.school.SchoolPostsFacade.Kind;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

interface SchoolPostRepository extends JpaRepository<SchoolPostEntity, Long> {

    String CURRENT_POSTS = """
            select post from SchoolPostEntity post
            where post.schoolId = :schoolId and post.kind = :kind
                and (post.expiresAt is null or post.expiresAt > :now)
                and (:query = '' or locate(lower(:query), lower(post.title)) > 0
                    or locate(lower(:query), lower(post.body)) > 0)
            """;

    @Query(CURRENT_POSTS)
    Slice<SchoolPostEntity> listForPublisher(Long schoolId, Kind kind, String query, Instant now, Pageable page);

    @Query(CURRENT_POSTS + """
            and (post.audience = :allMembers or exists (
                select candidate.id from SchoolPostEntity candidate join candidate.roleCodes roleCode
                where candidate.id = post.id and roleCode in :roles
            ))
            """)
    Slice<SchoolPostEntity> listForMember(Long schoolId, Kind kind, String query, Instant now,
                                          Audience allMembers, Set<String> roles, Pageable page);

    @Modifying
    @Query(value = """
            insert into school.post_publication_requests (school_id, author_user_id, request_id)
            values (:schoolId, :authorId, :requestId) on conflict do nothing
            """, nativeQuery = true)
    int claimPublication(Long schoolId, Long authorId, String requestId);

    @Query(value = """
            select post_id from school.post_publication_requests
            where school_id = :schoolId and author_user_id = :authorId and request_id = :requestId
            """, nativeQuery = true)
    Optional<Long> publicationPostId(Long schoolId, Long authorId, String requestId);

    @Modifying
    @Query(value = """
            update school.post_publication_requests set post_id = :postId
            where school_id = :schoolId and author_user_id = :authorId and request_id = :requestId
            """, nativeQuery = true)
    void completePublication(Long schoolId, Long authorId, String requestId, Long postId);

    @Modifying
    @Query(value = "delete from school.posts where school_id = :schoolId and id = :postId", nativeQuery = true)
    int withdraw(Long schoolId, Long postId);

    @Modifying
    @Query(value = "delete from school.posts where expires_at <= :now", nativeQuery = true)
    void purgeExpired(Instant now);
}
