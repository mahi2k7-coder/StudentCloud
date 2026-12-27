package com.studentcloud.studentmanagement.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.stereotype.Service;

import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class SqlWorkbenchService {

    private final JdbcTemplate jdbcTemplate;

    private static final int MAX_QUERY_LENGTH = 5000;
    private static final int MAX_ROWS = 500;

    public SqlWorkbenchService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Map<String, Object> executeSql(String sql) {

        if (sql == null || sql.trim().isEmpty()) {
            return failure("SQL query cannot be empty.");
        }

        sql = sql.trim();

        if (sql.length() > MAX_QUERY_LENGTH) {
            return failure("Query is too long. Maximum length is 5000 characters.");
        }

        // Allow one optional trailing semicolon.
        if (sql.endsWith(";")) {
            sql = sql.substring(0, sql.length() - 1).trim();
        }

        // Reject multiple SQL statements.
        if (sql.isEmpty() || sql.contains(";")) {
            return failure("Only one SQL statement is allowed at a time.");
        }

        String normalized = sql.toUpperCase(Locale.ROOT);

        // Reject SQL comments.
        if (normalized.contains("--")
                || normalized.contains("/*")
                || normalized.contains("*/")
                || normalized.contains("#")) {
            return failure("SQL comments are not allowed.");
        }

        // Identify the SQL command.
        String command = getCommand(normalized);

        if (command == null) {
            return failure("Unsupported SQL command.");
        }

        // Only explicitly supported commands.
        List<String> allowedCommands = List.of(
                "SELECT",
                "INSERT",
                "UPDATE",
                "DELETE",
                "CREATE",
                "ALTER",
                "DROP",
                "TRUNCATE"
        );

        if (!allowedCommands.contains(command)) {
            return failure("This SQL command is not permitted.");
        }

        // Restrict database and account administration.
        String[] blockedPatterns = {
                "DROP DATABASE",
                "CREATE DATABASE",
                "ALTER DATABASE",
                "DROP SCHEMA",
                "CREATE SCHEMA",
                "ALTER SCHEMA",
                "CREATE USER",
                "ALTER USER",
                "DROP USER",
                "GRANT ",
                "REVOKE ",
                "SHUTDOWN",
                "LOAD DATA",
                "INTO OUTFILE",
                "INTO DUMPFILE",
                "INFORMATION_SCHEMA",
                "MYSQL."
        };

        for (String pattern : blockedPatterns) {
            if (normalized.contains(pattern)) {
                return failure("This database administration operation is blocked.");
            }
        }

        // UPDATE must include WHERE.
        if (command.equals("UPDATE") && !normalized.contains(" WHERE ")) {
            return failure("UPDATE requires a WHERE clause.");
        }

        // DELETE must include WHERE.
        if (command.equals("DELETE") && !normalized.contains(" WHERE ")) {
            return failure("DELETE requires a WHERE clause.");
        }

        // Restrict DDL to table operations.
        if (command.equals("CREATE")
                && !normalized.startsWith("CREATE TABLE ")) {
            return failure("Only CREATE TABLE is supported.");
        }

        if (command.equals("ALTER")
                && !normalized.startsWith("ALTER TABLE ")) {
            return failure("Only ALTER TABLE is supported.");
        }

        if (command.equals("DROP")
                && !normalized.startsWith("DROP TABLE ")) {
            return failure("Only DROP TABLE is supported.");
        }

        if (command.equals("TRUNCATE")
                && !normalized.startsWith("TRUNCATE TABLE ")) {
            return failure("Only TRUNCATE TABLE is supported.");
        }

        try {

            final String finalSql = sql;
            final String finalCommand = command;

            return jdbcTemplate.execute(
                    (ConnectionCallback<Map<String, Object>>) connection -> {

                        try (Statement statement = connection.createStatement()) {

                            boolean hasResultSet = statement.execute(finalSql);

                            Map<String, Object> result = new LinkedHashMap<>();

                            result.put("success", true);
                            result.put("command", finalCommand);

                            if (hasResultSet) {

                                try (ResultSet rs = statement.getResultSet()) {

                                    ResultSetMetaData metadata = rs.getMetaData();

                                    int columnCount = metadata.getColumnCount();

                                    List<String> columns = new ArrayList<>();
                                    List<Map<String, Object>> rows = new ArrayList<>();

                                    for (int i = 1; i <= columnCount; i++) {
                                        columns.add(metadata.getColumnLabel(i));
                                    }

                                    boolean truncated = false;
                                    int count = 0;

                                    while (rs.next()) {

                                        if (count >= MAX_ROWS) {
                                            truncated = true;
                                            break;
                                        }

                                        Map<String, Object> row = new LinkedHashMap<>();

                                        for (int i = 1; i <= columnCount; i++) {
                                            row.put(
                                                    metadata.getColumnLabel(i),
                                                    rs.getObject(i)
                                            );
                                        }

                                        rows.add(row);
                                        count++;
                                    }

                                    result.put("columns", columns);
                                    result.put("rows", rows);
                                    result.put("rowCount", rows.size());
                                    result.put("affectedRows", 0);
                                    result.put("truncated", truncated);
                                    result.put("message", "SELECT query executed successfully.");
                                }

                            } else {

                                int affectedRows = statement.getUpdateCount();

                                if (affectedRows < 0) {
                                    affectedRows = 0;
                                }

                                result.put("columns", List.of());
                                result.put("rows", List.of());
                                result.put("rowCount", affectedRows);
                                result.put("affectedRows", affectedRows);
                                result.put("truncated", false);
                                result.put(
                                        "message",
                                        finalCommand + " command executed successfully."
                                );
                            }

                            return result;
                        }
                    }
            );

        } catch (Exception exception) {

            // Do not expose database internals to the browser.
            return failure(
                    "SQL execution failed. Check your SQL syntax, table names, and database permissions."
            );
        }
    }

    private String getCommand(String sql) {

        String[] parts = sql.split("\\s+", 2);

        if (parts.length == 0) {
            return null;
        }

        return parts[0];
    }

    private Map<String, Object> failure(String message) {

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("success", false);
        result.put("columns", List.of());
        result.put("rows", List.of());
        result.put("rowCount", 0);
        result.put("affectedRows", 0);
        result.put("truncated", false);
        result.put("message", message);

        return result;
    }
}