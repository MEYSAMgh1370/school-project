package com.example.roshdeandishe.school.internal;

import com.example.roshdeandishe.iam.IamFacade;
import com.example.roshdeandishe.iam.IamFacade.UserId;
import com.example.roshdeandishe.iam.shared.exception.IamError;
import com.example.roshdeandishe.iam.shared.exception.IamException;
import com.example.roshdeandishe.school.SchoolFacade.SchoolStatus;
import com.example.roshdeandishe.school.SchoolPostsFacade;
import com.example.roshdeandishe.school.shared.SchoolError;
import com.example.roshdeandishe.school.shared.SchoolException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
class SchoolPostsFacadeImpl implements SchoolPostsFacade {
    private static final int PAGE_SIZE = 20;
    private static final Sort FEED_ORDER = Sort.by(Sort.Direction.DESC, "publishedAt", "id");

    private final SchoolPostRepository posts;
    private final SchoolRepository schools;
    private final IamFacade iam;

    SchoolPostsFacadeImpl(SchoolPostRepository posts, SchoolRepository schools, IamFacade iam) {
        this.posts = posts;
        this.schools = schools;
        this.iam = iam;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Post> listForPublisher(Long schoolId, Kind kind, int page, String query) {
        activeSchoolMember(schoolId);
        Instant now = Instant.now();
        Slice<Post> results = posts.listForPublisher(schoolId, kind, searchText(query), now, pageRequest(page))
                .map(SchoolPostsFacadeImpl::publisherPost);
        return new Page<>(results.getContent(), results.getNumber(), results.hasNext(), now);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MemberPost> listForMember(Long schoolId, Kind kind, int page, String query) {
        Set<String> roles = memberRoles(schoolId);
        Instant now = Instant.now();
        Slice<SchoolPostEntity> visible = posts.listForMember(schoolId, kind, searchText(query), now,
                Audience.ALL, roles, pageRequest(page));
        // Resolve only names on this member's authorized story page, in one batch.
        Map<Long, String> authors = kind == Kind.STORY
                ? iam.findUserNames(visible.stream().map(SchoolPostEntity::getAuthorUserId).distinct().toList())
                : Map.of();
        List<MemberPost> items = visible.stream().map(post -> new MemberPost(post.getId(), post.getKind(),
                post.getTitle(), post.getBody(), post.getPublishedAt(), post.getExpiresAt(), post.isHasVideo(),
                authors.get(post.getAuthorUserId()))).toList();
        return new Page<>(items, visible.getNumber(), visible.hasNext(), now);
    }

    private Set<String> memberRoles(Long schoolId) {
        UserId user = activeSchoolMember(schoolId);
        Set<String> roles = iam.findActiveRoleCodes(user, schoolId);
        if (roles.isEmpty()) {
            throw new IamException(new IamError.MembershipNotFound(user.value(), schoolId));
        }
        return roles;
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] videoForMember(Long schoolId, Long postId) {
        Set<String> roles = memberRoles(schoolId);
        return posts.memberVideo(schoolId, postId, Instant.now(), Audience.ALL, roles)
                .flatMap(posts::video).orElseThrow(() -> new SchoolException(new SchoolError.PostNotFound()));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] videoForPublisher(Long schoolId, Long postId) {
        activeSchoolMember(schoolId);
        return posts.publisherVideo(schoolId, postId, Instant.now())
                .flatMap(posts::video).orElseThrow(() -> new SchoolException(new SchoolError.PostNotFound()));
    }

    @Override
    public List<AudienceRole> audienceRoles(Long schoolId) {
        activeSchoolMember(schoolId);
        return selectableRoles(schoolId);
    }

    @Override
    @Transactional
    public Post publish(Long schoolId, Kind kind, String title, String body, Audience audience, List<String> roleCodes,
                        String requestId, byte[] video) {
        UserId author = activeSchoolMember(schoolId);
        Instant now = Instant.now();
        if (requestId != null) {
            if (!requestId.matches("[0-9a-f]{32}")) {
                throw invalid("requestId", "شناسهٔ درخواست انتشار نامعتبر است.");
            }
            if (posts.claimPublication(schoolId, author.value(), requestId) == 0) {
                return posts.publicationPostId(schoolId, author.value(), requestId)
                        .flatMap(posts::findById)
                        .filter(post -> post.getExpiresAt() == null || post.getExpiresAt().isAfter(now))
                        .map(SchoolPostsFacadeImpl::publisherPost)
                        .orElseThrow(() -> new SchoolException(new SchoolError.PostNotFound()));
            }
        }
        if (kind == null) {
            throw invalid("kind", "نوع پیام را انتخاب کنید.");
        }
        if (video != null) {
            if (kind != Kind.STORY || !StoryVideo.valid(video)) {
                throw invalid("video", "برای استوری یک ویدیوی MP4 تا ۶ مگابایت انتخاب کنید.");
            }
            if (title == null || title.isBlank()) {
                title = "استوری ویدیویی";
            }
        }
        String cleanTitle = requiredText("title", "عنوان", title, 120);
        String cleanBody = video != null && (body == null || body.isBlank()) ? ""
                : requiredText("body", "متن پیام", body, kind == Kind.STORY ? 1000 : 4000);
        Set<String> roles = validateRoles(schoolId, audience, roleCodes);
        Instant expiry = kind == Kind.STORY ? now.plus(Duration.ofHours(24)) : null;
        SchoolPostEntity post = posts.save(new SchoolPostEntity(schoolId, author.value(), kind, cleanTitle, cleanBody,
                audience, roles, now, expiry, video != null));
        if (video != null) {
            posts.saveVideo(post.getId(), video);
        }
        if (requestId != null) {
            posts.completePublication(schoolId, author.value(), requestId, post.getId());
        }
        return publisherPost(post);
    }

    @Override
    @Transactional
    public void withdraw(Long schoolId, Long postId) {
        activeSchoolMember(schoolId);
        if (posts.withdraw(schoolId, postId) == 0) {
            throw new SchoolException(new SchoolError.PostNotFound());
        }
    }

    @Scheduled(cron = "0 35 * * * *")
    @Transactional
    public void purgeExpiredStories() {
        posts.purgeExpired(Instant.now());
    }

    private UserId activeSchoolMember(Long schoolId) {
        UserId user = iam.currentUserId();
        if (!iam.isUserActive(user)) {
            throw new IamException(new IamError.MembershipNotFound(user.value(), schoolId));
        }
        if (!schools.existsByIdAndStatus(schoolId, SchoolStatus.ACTIVE)) {
            throw new SchoolException(new SchoolError.SchoolNotFound(schoolId));
        }
        return user;
    }

    private List<AudienceRole> selectableRoles(Long schoolId) {
        return iam.listRoles(schoolId).stream()
                .map(role -> new AudienceRole(role.code(), role.displayName()))
                .sorted(Comparator.comparing(AudienceRole::displayName))
                .toList();
    }

    private Set<String> validateRoles(Long schoolId, Audience audience, List<String> roleCodes) {
        if (audience == null) {
            throw invalid("audience", "مخاطبان پیام را مشخص کنید.");
        }
        Set<String> wanted = roleCodes == null ? Set.of() : new HashSet<>(roleCodes);
        if (audience == Audience.ALL) {
            if (!wanted.isEmpty()) {
                throw invalid("roleCodes", "برای ارسال به همهٔ اعضا، نقش‌های انتخابی را پاک کنید.");
            }
            return Set.of();
        }
        if (wanted.isEmpty()) {
            throw invalid("roleCodes", "دست‌کم یک نقش را انتخاب کنید.");
        }
        Set<String> allowed = new HashSet<>();
        selectableRoles(schoolId).forEach(role -> allowed.add(role.code()));
        if (!allowed.containsAll(wanted)) {
            throw invalid("roleCodes", "فقط نقش‌های همین مدرسه را انتخاب کنید.");
        }
        return wanted;
    }

    private static String requiredText(String field, String label, String value, int limit) {
        String clean = value == null ? "" : value.strip();
        if (clean.isBlank() || clean.length() > limit || clean.indexOf('\0') >= 0) {
            throw invalid(field, "«" + label + "» را وارد کنید. متن باید در محدودهٔ مجاز فیلد باشد.");
        }
        return clean;
    }

    private static String searchText(String query) {
        if (query.length() > 100 || query.indexOf('\0') >= 0) {
            throw invalid("q", "عبارت جست‌وجو باید حداکثر ۱۰۰ نویسه داشته باشد.");
        }
        return query.strip();
    }

    private static PageRequest pageRequest(int page) {
        if (page < 0 || page > Integer.MAX_VALUE / PAGE_SIZE) {
            throw invalid("page", "شمارهٔ صفحه نامعتبر است.");
        }
        return PageRequest.of(page, PAGE_SIZE, FEED_ORDER);
    }

    private static SchoolException invalid(String field, String reason) {
        return new SchoolException(new SchoolError.InvalidPost(field, reason));
    }

    private static Post publisherPost(SchoolPostEntity post) {
        return new Post(post.getId(), post.getKind(), post.getTitle(), post.getBody(), post.getAudience(),
                post.getRoleCodes().stream().sorted().toList(), post.getPublishedAt(), post.getExpiresAt(), post.isHasVideo());
    }
}
