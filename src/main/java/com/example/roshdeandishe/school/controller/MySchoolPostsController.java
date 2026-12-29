package com.example.roshdeandishe.school.controller;

import com.example.roshdeandishe.school.SchoolPostsFacade;
import com.example.roshdeandishe.school.SchoolPostsFacade.Kind;
import com.example.roshdeandishe.school.SchoolPostsFacade.MemberPost;
import com.example.roshdeandishe.school.SchoolPostsFacade.Page;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The feed is scoped to active memberships in the path school. */
@RestController
public class MySchoolPostsController {
    private final SchoolPostsFacade posts;

    public MySchoolPostsController(SchoolPostsFacade posts) {
        this.posts = posts;
    }

    @GetMapping("/api/me/schools/{schoolId}/school-posts")
    public Page<MemberPost> list(@PathVariable Long schoolId,
                                 @RequestParam(defaultValue = "ANNOUNCEMENT") Kind kind,
                                 @RequestParam(defaultValue = "0") int page,
                                 @RequestParam(defaultValue = "") String q) {
        return posts.listForMember(schoolId, kind, page, q);
    }

    @GetMapping(value = "/api/me/schools/{schoolId}/school-posts/{postId}/video", produces = "video/mp4")
    public ResponseEntity<byte[]> video(@PathVariable Long schoolId, @PathVariable Long postId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(posts.videoForMember(schoolId, postId));
    }
}
