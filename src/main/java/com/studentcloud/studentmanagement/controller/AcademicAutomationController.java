package com.studentcloud.studentmanagement.controller;

import com.studentcloud.studentmanagement.service.AcademicAutomationService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/academic")
@CrossOrigin(origins = "*")
public class AcademicAutomationController {

    private final AcademicAutomationService academicAutomationService;

    public AcademicAutomationController(
            AcademicAutomationService academicAutomationService) {

        this.academicAutomationService = academicAutomationService;
    }

    @PostMapping("/preview")
    public ResponseEntity<Map<String, Object>> previewExamResults(

            @RequestParam("file") MultipartFile file,

            @RequestParam(
                    value = "passPercentage",
                    defaultValue = "40"
            ) double passPercentage) {

        Map<String, Object> response =
                academicAutomationService.previewExamResults(
                        file,
                        passPercentage
                );

        boolean success = Boolean.TRUE.equals(
                response.get("success")
        );

        if (success) {
            return ResponseEntity.ok(response);
        }

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(response);
    }
}