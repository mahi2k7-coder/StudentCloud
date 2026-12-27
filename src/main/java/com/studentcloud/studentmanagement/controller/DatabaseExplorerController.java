package com.studentcloud.studentmanagement.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/sql")
public class DatabaseExplorerController {

    private final JdbcTemplate jdbcTemplate;

    public DatabaseExplorerController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/tables")
    public ResponseEntity<Map<String, Object>> getTables() {

        try {
            List<Map<String, Object>> tables =
                    jdbcTemplate.execute((Connection connection) -> {

                List<Map<String, Object>> tableList = new ArrayList<>();

                DatabaseMetaData metadata = connection.getMetaData();
                String catalog = connection.getCatalog();

                try (ResultSet tableResults =
                             metadata.getTables(
                                     catalog, null, "%", new String[]{"TABLE"})) {

                    while (tableResults.next()) {

                        String tableName =
                                tableResults.getString("TABLE_NAME");

                        List<Map<String, Object>> columns =
                                new ArrayList<>();

                        try (ResultSet columnResults =
                                     metadata.getColumns(
                                             catalog, null, tableName, "%")) {

                            while (columnResults.next()) {

                                Map<String, Object> column =
                                        new LinkedHashMap<>();

                                column.put("name",
                                        columnResults.getString("COLUMN_NAME"));

                                column.put("type",
                                        columnResults.getString("TYPE_NAME"));

                                column.put("size",
                                        columnResults.getInt("COLUMN_SIZE"));

                                column.put("nullable",
                                        columnResults.getInt("NULLABLE") == 1);

                                columns.add(column);
                            }
                        }

                        Map<String, Object> table =
                                new LinkedHashMap<>();

                        table.put("tableName", tableName);
                        table.put("columns", columns);

                        tableList.add(table);
                    }
                }

                return tableList;
            });

            Map<String, Object> response = new LinkedHashMap<>();

            response.put("success", true);
            response.put("database", "studentcloud");
            response.put("tableCount", tables.size());
            response.put("tables", tables);

            return ResponseEntity.ok(response);

        } catch (Exception exception) {

            Map<String, Object> response = new LinkedHashMap<>();

            response.put("success", false);
            response.put("message",
                    "Unable to retrieve database information.");

            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(response);
        }
    }
}