package com.example.roshdeandishe.school.controller;

import com.example.roshdeandishe.iam.shared.RequiresModule;
import com.example.roshdeandishe.iam.shared.RequiresPermission;
import com.example.roshdeandishe.platform.TenantContext;
import com.example.roshdeandishe.school.SchoolPostsFacade;
import com.example.roshdeandishe.school.SchoolPostsFacade.AudienceRole;
import com.example.roshdeandishe.school.SchoolPostsFacade.Kind;
import com.example.roshdeandishe.school.SchoolPostsFacade.Page;
import com.example.roshdeandishe.school.SchoolPostsFacade.Post;
import com.example.roshdeandishe.school.dto.request.PublishSchoolPostRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/admin/schools/{schoolId}/school-posts")
@RequiresModule("SCHOOL_COMMUNICATIONS")
@RequiresPermission("SCHOOL_POST_MANAGE")
public class SchoolPostsController {

    private final SchoolPostsFacade posts;

    public SchoolPostsController(SchoolPostsFacade posts) {
        this.posts = posts;
    }

    @GetMapping
    public Page<Post> list(@PathVariable Long schoolId,
                           @RequestParam(defaultValue = "ANNOUNCEMENT") Kind kind,
                           @RequestParam(defaultValue = "0") int page,
                           @RequestParam(defaultValue = "") String q) {
        TenantContext.requireMatches(schoolId);
        return posts.listForPublisher(schoolId, kind, page, q);
    }

    @GetMapping("/audiences")
    public List<AudienceRole> audiences(@PathVariable Long schoolId) {
        TenantContext.requireMatches(schoolId);
        return posts.audienceRoles(schoolId);
    }

    @PostMapping(consumes = "application/json")
    @ResponseStatus(HttpStatus.CREATED)
    public Post publish(@PathVariable Long schoolId, @RequestBody PublishSchoolPostRequest request) {
        TenantContext.requireMatches(schoolId);
        return posts.publish(schoolId, request.kind(), request.title(), request.body(), request.audience(),
                request.roleCodes(), request.requestId(), null);
    }

    @PostMapping(consumes = "multipart/form-data")
    @ResponseStatus(HttpStatus.CREATED)
    public Post publishVideo(@PathVariable Long schoolId, @RequestPart PublishSchoolPostRequest post,
                             @RequestPart MultipartFile video) throws IOException {
        TenantContext.requireMatches(schoolId);
        return posts.publish(schoolId, post.kind(), post.title(), post.body(), post.audience(),
                post.roleCodes(), post.requestId(), video.getBytes());
    }

    @DeleteMapping("/{postId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@PathVariable Long schoolId, @PathVariable Long postId) {
        TenantContext.requireMatches(schoolId);
        posts.withdraw(schoolId, postId);
    }

    @GetMapping(value = "/{postId}/video", produces = "video/mp4")
    public ResponseEntity<byte[]> video(@PathVariable Long schoolId, @PathVariable Long postId) {
        TenantContext.requireMatches(schoolId);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(posts.videoForPublisher(schoolId, postId));
    }
}
