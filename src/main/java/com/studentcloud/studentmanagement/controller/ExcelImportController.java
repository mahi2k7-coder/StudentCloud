package com.studentcloud.studentmanagement.controller;

import com.studentcloud.studentmanagement.service.ExcelImportService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/excel")
@CrossOrigin(origins = "*")
public class ExcelImportController {

    private final ExcelImportService excelImportService;

    public ExcelImportController(ExcelImportService excelImportService) {
        this.excelImportService = excelImportService;
    }

    // Preview Excel file without saving records
    @PostMapping(
            value = "/preview",
            consumes = "multipart/form-data"
    )
    public ResponseEntity<Map<String, Object>> previewExcel(
            @RequestParam("file") MultipartFile file) {

        Map<String, Object> result =
                excelImportService.previewExcel(file);

        if (Boolean.FALSE.equals(result.get("success"))) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(result);
        }

        return ResponseEntity.ok(result);
    }

    // Import valid Excel records into MySQL
    @PostMapping(
            value = "/import",
            consumes = "multipart/form-data"
    )
    public ResponseEntity<Map<String, Object>> importExcel(
            @RequestParam("file") MultipartFile file) {

        Map<String, Object> result =
                excelImportService.importExcel(file);

        if (Boolean.FALSE.equals(result.get("success"))) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(result);
        }

        return ResponseEntity.ok(result);
    }
}