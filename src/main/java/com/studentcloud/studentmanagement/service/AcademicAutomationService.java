package com.studentcloud.studentmanagement.service;

import com.studentcloud.studentmanagement.entity.Student;
import com.studentcloud.studentmanagement.repository.StudentRepository;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
public class AcademicAutomationService {

    private final StudentRepository studentRepository;

    public AcademicAutomationService(StudentRepository studentRepository) {
        this.studentRepository = studentRepository;
    }

    public Map<String, Object> previewExamResults(
            MultipartFile file,
            double passPercentage) {

        Map<String, Object> response = new LinkedHashMap<>();

        List<Map<String, Object>> validRows = new ArrayList<>();
        List<Map<String, Object>> invalidRows = new ArrayList<>();
        List<Map<String, Object>> studentResults = new ArrayList<>();

        Map<Long, StudentSummary> summaries = new LinkedHashMap<>();
        Set<String> duplicateChecker = new HashSet<>();

        try {

            if (file == null || file.isEmpty()) {
                throw new IllegalArgumentException("Please upload an Excel file.");
            }

            if (!file.getOriginalFilename().toLowerCase().endsWith(".xlsx")) {
                throw new IllegalArgumentException(
                        "Only .xlsx Excel files are supported.");
            }

            if (passPercentage < 0 || passPercentage > 100) {
                throw new IllegalArgumentException(
                        "Pass percentage must be between 0 and 100.");
            }

            try (InputStream inputStream = file.getInputStream();
                 Workbook workbook = new XSSFWorkbook(inputStream)) {

                Sheet sheet = workbook.getSheetAt(0);

                if (sheet.getPhysicalNumberOfRows() < 2) {
                    throw new IllegalArgumentException(
                            "The Excel file does not contain examination records.");
                }

                DataFormatter formatter = new DataFormatter();
                FormulaEvaluator evaluator =
                        workbook.getCreationHelper().createFormulaEvaluator();

                Row headerRow = sheet.getRow(0);

                if (headerRow == null) {
                    throw new IllegalArgumentException(
                            "Excel header row is missing.");
                }

                Map<String, Integer> headers = new HashMap<>();

                for (Cell cell : headerRow) {

                    String header = formatter
                            .formatCellValue(cell, evaluator)
                            .trim()
                            .toLowerCase();

                    if (header.isEmpty()) {
                        continue;
                    }

                    if (headers.containsKey(header)) {
                        throw new IllegalArgumentException(
                                "Duplicate Excel column: " + header);
                    }

                    headers.put(header, cell.getColumnIndex());
                }

                String[] requiredHeaders = {
                        "student id",
                        "subject",
                        "marks obtained",
                        "maximum marks"
                };

                for (String required : requiredHeaders) {

                    if (!headers.containsKey(required)) {
                        throw new IllegalArgumentException(
                                "Missing required column: " + required);
                    }
                }

                int totalRows = 0;

                for (int rowIndex = 1;
                     rowIndex <= sheet.getLastRowNum();
                     rowIndex++) {

                    Row row = sheet.getRow(rowIndex);

                    if (row == null || isEmptyRow(row, formatter, evaluator)) {
                        continue;
                    }

                    totalRows++;

                    int excelRowNumber = rowIndex + 1;

                    try {

                        String studentIdText = getCellValue(
                                row, headers.get("student id"),
                                formatter, evaluator);

                        String subject = getCellValue(
                                row, headers.get("subject"),
                                formatter, evaluator);

                        String marksText = getCellValue(
                                row, headers.get("marks obtained"),
                                formatter, evaluator);

                        String maximumMarksText = getCellValue(
                                row, headers.get("maximum marks"),
                                formatter, evaluator);

                        if (studentIdText.isBlank()
                                || subject.isBlank()
                                || marksText.isBlank()
                                || maximumMarksText.isBlank()) {

                            throw new IllegalArgumentException(
                                    "One or more required values are missing.");
                        }

                        Long studentId = new BigDecimal(studentIdText)
                                .longValueExact();

                        BigDecimal marks = new BigDecimal(marksText);
                        BigDecimal maximumMarks =
                                new BigDecimal(maximumMarksText);

                        if (studentId <= 0) {
                            throw new IllegalArgumentException(
                                    "Student ID must be positive.");
                        }

                        if (marks.compareTo(BigDecimal.ZERO) < 0
                                || maximumMarks.compareTo(BigDecimal.ZERO) <= 0) {

                            throw new IllegalArgumentException(
                                    "Marks must be non-negative and maximum marks must be positive.");
                        }

                        if (marks.compareTo(maximumMarks) > 0) {
                            throw new IllegalArgumentException(
                                    "Obtained marks cannot exceed maximum marks.");
                        }

                        String duplicateKey =
                                studentId + "|" + subject.toLowerCase();

                        if (!duplicateChecker.add(duplicateKey)) {
                            throw new IllegalArgumentException(
                                    "Duplicate subject entry for this student.");
                        }

                        Optional<Student> studentOptional =
                                studentRepository.findById(studentId);

                        if (studentOptional.isEmpty()) {
                            throw new IllegalArgumentException(
                                    "Student ID " + studentId
                                            + " was not found in StudentCloud.");
                        }

                        Student student = studentOptional.get();

                        double percentage = marks
                                .multiply(BigDecimal.valueOf(100))
                                .divide(maximumMarks, 2, RoundingMode.HALF_UP)
                                .doubleValue();

                        boolean passed = percentage >= passPercentage;

                        Map<String, Object> resultRow =
                                new LinkedHashMap<>();

                        resultRow.put("excelRow", excelRowNumber);
                        resultRow.put("studentId", studentId);
                        resultRow.put("studentName", student.getName());
                        resultRow.put("subject", subject);
                        resultRow.put("marksObtained", marks);
                        resultRow.put("maximumMarks", maximumMarks);
                        resultRow.put("percentage", percentage);
                        resultRow.put("result", passed ? "PASS" : "FAIL");

                        validRows.add(resultRow);

                        StudentSummary summary = summaries.computeIfAbsent(
                                studentId,
                                id -> new StudentSummary(
                                        id, student.getName()));

                        summary.addResult(
                                marks,
                                maximumMarks,
                                passed,
                                subject);

                    } catch (Exception exception) {

                        Map<String, Object> error =
                                new LinkedHashMap<>();

                        error.put("excelRow", excelRowNumber);
                        error.put("reason", exception.getMessage());

                        invalidRows.add(error);
                    }
                }

                for (StudentSummary summary : summaries.values()) {

                    double percentage = summary.maximumMarks == 0
                            ? 0
                            : (summary.obtainedMarks * 100)
                            / summary.maximumMarks;

                    Map<String, Object> studentResult =
                            new LinkedHashMap<>();

                    studentResult.put("studentId", summary.studentId);
                    studentResult.put("studentName", summary.studentName);
                    studentResult.put("subjectCount", summary.subjectCount);
                    studentResult.put("totalMarks", summary.obtainedMarks);
                    studentResult.put("maximumMarks", summary.maximumMarks);
                    studentResult.put(
                            "percentage",
                            Math.round(percentage * 100.0) / 100.0);

                    studentResult.put(
                            "failedSubjects",
                            summary.failedSubjects);

                    studentResult.put(
                            "eligibility",
                            summary.failedSubjects.isEmpty()
                                    ? "ELIGIBLE"
                                    : "NOT ELIGIBLE");

                    studentResults.add(studentResult);
                }

                response.put("success", true);
                response.put("filename", file.getOriginalFilename());
                response.put("totalRows", totalRows);
                response.put("validCount", validRows.size());
                response.put("invalidCount", invalidRows.size());
                response.put("studentCount", studentResults.size());
                response.put("passPercentage", passPercentage);

                response.put("validRows", validRows);
                response.put("invalidRows", invalidRows);
                response.put("studentResults", studentResults);

                response.put(
                        "message",
                        "Examination results processed successfully.");

            }

        } catch (Exception exception) {

            response.put("success", false);
            response.put("message", exception.getMessage());
        }

        return response;
    }

    private String getCellValue(
            Row row,
            int columnIndex,
            DataFormatter formatter,
            FormulaEvaluator evaluator) {

        Cell cell = row.getCell(
                columnIndex,
                Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);

        if (cell == null) {
            return "";
        }

        return formatter.formatCellValue(cell, evaluator).trim();
    }

    private boolean isEmptyRow(
            Row row,
            DataFormatter formatter,
            FormulaEvaluator evaluator) {

        for (Cell cell : row) {

            if (!formatter.formatCellValue(cell, evaluator)
                    .trim().isEmpty()) {

                return false;
            }
        }

        return true;
    }

    private static class StudentSummary {

        private final Long studentId;
        private final String studentName;

        private double obtainedMarks = 0;
        private double maximumMarks = 0;

        private int subjectCount = 0;

        private final List<String> failedSubjects =
                new ArrayList<>();

        StudentSummary(Long studentId, String studentName) {
            this.studentId = studentId;
            this.studentName = studentName;
        }

        void addResult(
                BigDecimal marks,
                BigDecimal maximum,
                boolean passed,
                String subject) {

            obtainedMarks += marks.doubleValue();
            maximumMarks += maximum.doubleValue();

            subjectCount++;

            if (!passed) {
                failedSubjects.add(subject);
            }
        }
    }
}