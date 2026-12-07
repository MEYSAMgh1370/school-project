package com.example.roshdeandishe.academic.controller;

import com.example.roshdeandishe.academic.HomeworkFacade;
import com.example.roshdeandishe.academic.HomeworkFacade.StudentHomework;
import com.example.roshdeandishe.academic.HomeworkFacade.Submission;
import com.example.roshdeandishe.academic.dto.request.SubmitHomeworkRequest;
import com.example.roshdeandishe.iam.IamFacade;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Homework self-service checks both the active student role and the path school's entitlement in the facade. */
@RestController
@RequestMapping("/api/me/schools/{schoolId}/homework")
public class MyHomeworkController {
    private final HomeworkFacade homework;
    private final IamFacade iam;

    public MyHomeworkController(HomeworkFacade homework, IamFacade iam) {
        this.homework = homework;
        this.iam = iam;
    }

    @GetMapping
    public List<StudentHomework> assignments(@PathVariable Long schoolId) {
        return homework.studentHomework(schoolId, iam.currentUserId().value());
    }

    @PutMapping("/{assignmentId}/submission")
    public Submission submit(@PathVariable Long schoolId, @PathVariable Long assignmentId,
                             @RequestBody SubmitHomeworkRequest request) {
        return homework.submit(schoolId, iam.currentUserId().value(), assignmentId, request.answer());
    }
}
