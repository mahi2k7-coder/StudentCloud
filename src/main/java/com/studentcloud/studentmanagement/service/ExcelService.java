package com.studentcloud.studentmanagement.service;

import com.studentcloud.studentmanagement.entity.Student;
import com.studentcloud.studentmanagement.repository.StudentRepository;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

@Service
public class ExcelService {

    private final StudentRepository studentRepository;

    public ExcelService(StudentRepository studentRepository) {
        this.studentRepository = studentRepository;
    }

    public byte[] exportStudents() throws IOException {

        List<Student> students = studentRepository.findAll();

        Workbook workbook = new XSSFWorkbook();

        Sheet sheet = workbook.createSheet("Students");

        Row header = sheet.createRow(0);

        String[] columns = {
            "S.No", "Student ID", "Name",
            "Email", "Department", "Age"
        };

        for (int i = 0; i < columns.length; i++) {
            header.createCell(i).setCellValue(columns[i]);
        }

        int rowNumber = 1;

        for (Student student : students) {

            Row row = sheet.createRow(rowNumber);

            row.createCell(0).setCellValue(rowNumber);
            row.createCell(1).setCellValue(student.getId());
            row.createCell(2).setCellValue(student.getName());
            row.createCell(3).setCellValue(student.getEmail());
            row.createCell(4).setCellValue(student.getDepartment());
            row.createCell(5).setCellValue(student.getAge());

            rowNumber++;
        }

        for (int i = 0; i < columns.length; i++) {
            sheet.autoSizeColumn(i);
        }

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        workbook.write(outputStream);
        workbook.close();

        return outputStream.toByteArray();
    }
}