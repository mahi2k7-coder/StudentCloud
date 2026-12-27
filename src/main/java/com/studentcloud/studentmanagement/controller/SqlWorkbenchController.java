package com.studentcloud.studentmanagement.controller;

import com.studentcloud.studentmanagement.service.SqlWorkbenchService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/sql")
public class SqlWorkbenchController {

    private final SqlWorkbenchService sqlWorkbenchService;

    public SqlWorkbenchController(SqlWorkbenchService sqlWorkbenchService) {
        this.sqlWorkbenchService = sqlWorkbenchService;
    }

    @PostMapping("/execute")
    public ResponseEntity<Map<String, Object>> executeQuery(
            @RequestBody Map<String, String> request) {

        String sql = request.get("query");

        Map<String, Object> result =
                sqlWorkbenchService.executeSql(sql);

        if (Boolean.TRUE.equals(result.get("success"))) {
            return ResponseEntity.ok(result);
        }

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(result);
    }
}