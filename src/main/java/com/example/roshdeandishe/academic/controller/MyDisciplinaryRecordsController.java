package com.example.roshdeandishe.academic.controller;

import com.example.roshdeandishe.academic.DisciplinaryRecordsFacade;
import com.example.roshdeandishe.academic.DisciplinaryRecordsFacade.FamilyRecord;
import com.example.roshdeandishe.academic.DisciplinaryRecordsFacade.StudentChoice;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/me/schools/{schoolId}/disciplinary-records")
public class MyDisciplinaryRecordsController {
    private final DisciplinaryRecordsFacade records;

    public MyDisciplinaryRecordsController(DisciplinaryRecordsFacade records) {
        this.records = records;
    }

    @GetMapping
    public List<FamilyRecord> list(@PathVariable Long schoolId, @RequestParam(required = false) Long studentId,
                                  @RequestParam(required = false) Long beforeId) {
        return records.finalizedForFamily(schoolId, studentId, beforeId);
    }

    @GetMapping("/students")
    public List<StudentChoice> students(@PathVariable Long schoolId) {
        return records.familyStudents(schoolId);
    }
}
