package com.studentcloud.studentmanagement.service;

import com.studentcloud.studentmanagement.entity.Student;
import com.studentcloud.studentmanagement.repository.StudentRepository;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.*;

@Service
public class ExcelImportService {

    private final StudentRepository studentRepository;

    public ExcelImportService(StudentRepository studentRepository) {
        this.studentRepository = studentRepository;
    }

    public Map<String, Object> previewExcel(MultipartFile file) {
        return processExcel(file, false);
    }

    public Map<String, Object> importExcel(MultipartFile file) {
        return processExcel(file, true);
    }

    private Map<String, Object> processExcel(
            MultipartFile file,
            boolean saveRecords
    ) {

        Map<String, Object> response = new LinkedHashMap<>();

        List<Map<String, Object>> validRows = new ArrayList<>();
        List<Map<String, Object>> invalidRows = new ArrayList<>();
        List<Student> studentsToSave = new ArrayList<>();

        Set<String> uploadedEmails = new HashSet<>();
        Set<String> uploadedNames = new HashSet<>();

        if (file == null || file.isEmpty()) {
            response.put("success", false);
            response.put("message", "Please upload an Excel file.");
            return response;
        }

        String filename = file.getOriginalFilename();

        if (filename == null ||
                !filename.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            response.put("success", false);
            response.put("message", "Only .xlsx files are supported.");
            return response;
        }

        try (
                InputStream inputStream = file.getInputStream();
                Workbook workbook = new XSSFWorkbook(inputStream)
        ) {

            if (workbook.getNumberOfSheets() == 0) {
                throw new IllegalArgumentException("No worksheet found.");
            }

            Sheet sheet = workbook.getSheetAt(0);
            Row headerRow = sheet.getRow(0);

            if (headerRow == null || sheet.getLastRowNum() < 1) {
                throw new IllegalArgumentException(
                        "Excel must contain headers and student records."
                );
            }

            DataFormatter formatter = new DataFormatter();
            Map<String, Integer> columns = new HashMap<>();

            for (Cell cell : headerRow) {

                String header = formatter.formatCellValue(cell)
                        .trim()
                        .toLowerCase(Locale.ROOT);

                if (!header.isEmpty()) {
                    if (columns.containsKey(header)) {
                        throw new IllegalArgumentException(
                                "Duplicate column: " + header
                        );
                    }
                    columns.put(header, cell.getColumnIndex());
                }
            }

            String[] requiredColumns = {
                    "name", "email", "department", "age"
            };

            for (String column : requiredColumns) {
                if (!columns.containsKey(column)) {
                    throw new IllegalArgumentException(
                            "Missing required column: " + column
                    );
                }
            }

            for (int rowIndex = 1;
                 rowIndex <= sheet.getLastRowNum();
                 rowIndex++) {

                Row row = sheet.getRow(rowIndex);

                if (row == null) {
                    continue;
                }

                String name = getCellValue(
                        row, columns.get("name"), formatter
                );

                String email = getCellValue(
                        row, columns.get("email"), formatter
                );

                String department = getCellValue(
                        row, columns.get("department"), formatter
                );

                String ageText = getCellValue(
                        row, columns.get("age"), formatter
                );

                String normalizedEmail =
                        email.toLowerCase(Locale.ROOT);

                String normalizedName =
                        name.toLowerCase(Locale.ROOT);

                List<String> errors = new ArrayList<>();
                List<String> warnings = new ArrayList<>();

                Integer age = null;

                // Name validation
                if (name.isBlank()) {
                    errors.add("Student name is required.");
                } else if (!uploadedNames.add(normalizedName)) {
                    warnings.add(
                            "Another uploaded record has the same name."
                    );
                }

                // Email validation
                if (email.isBlank()) {
                    errors.add("Email is required.");
                } else if (!email.matches(
                        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
                )) {
                    errors.add("Invalid email address.");
                } else if (!uploadedEmails.add(normalizedEmail)) {
                    errors.add("Duplicate email in uploaded Excel file.");
                } else if (studentRepository.existsByEmailIgnoreCase(email)) {
                    errors.add("Email already exists in StudentCloud.");
                }

                // Department validation
                if (department.isBlank()) {
                    errors.add("Department is required.");
                }

                // Age validation
                try {
                    double parsedAge = Double.parseDouble(ageText);

                    if (!Double.isFinite(parsedAge)
                            || parsedAge != Math.floor(parsedAge)) {
                        errors.add("Age must be a whole number.");
                    } else if (parsedAge < 16 || parsedAge > 60) {
                        errors.add("Age must be between 16 and 60.");
                    } else {
                        age = (int) parsedAge;
                    }

                } catch (NumberFormatException exception) {
                    errors.add("Age must be a valid whole number.");
                }

                Map<String, Object> studentData =
                        new LinkedHashMap<>();

                studentData.put("excelRow", rowIndex + 1);
                studentData.put("name", name);
                studentData.put("email", email);
                studentData.put("department", department);
                studentData.put("age", age);

                if (errors.isEmpty()) {

                    studentData.put("status", "VALID");

                    if (!warnings.isEmpty()) {
                        studentData.put("warnings", warnings);
                    }

                    validRows.add(studentData);

                    studentsToSave.add(
                            new Student(name, email, department, age)
                    );

                } else {

                    studentData.put("status", "INVALID");
                    studentData.put("errors", errors);

                    if (!warnings.isEmpty()) {
                        studentData.put("warnings", warnings);
                    }

                    invalidRows.add(studentData);
                }
            }

            if (saveRecords && !studentsToSave.isEmpty()) {
                studentRepository.saveAll(studentsToSave);
            }

            response.put("success", true);
            response.put("filename", filename);
            response.put("totalRows",
                    validRows.size() + invalidRows.size());
            response.put("validCount", validRows.size());
            response.put("invalidCount", invalidRows.size());
            response.put("validRows", validRows);
            response.put("invalidRows", invalidRows);
            response.put("importedCount",
                    saveRecords ? studentsToSave.size() : 0);

            response.put(
                    "message",
                    saveRecords
                            ? "Excel import completed successfully."
                            : "Excel preview generated successfully."
            );

        } catch (IllegalArgumentException exception) {

            response.put("success", false);
            response.put("message", exception.getMessage());

        } catch (Exception exception) {

            response.put("success", false);
            response.put(
                    "message",
                    "Unable to process Excel file. Check the file format."
            );
        }

        return response;
    }

    private String getCellValue(
            Row row,
            Integer columnIndex,
            DataFormatter formatter
    ) {

        if (columnIndex == null) {
            return "";
        }

        Cell cell = row.getCell(columnIndex);

        if (cell == null) {
            return "";
        }

        return formatter.formatCellValue(cell).trim();
    }
}
