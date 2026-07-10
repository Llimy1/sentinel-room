package com.sentinelroom.gateway.db;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * db.query.readonly 실구현. select/explain만 허용하고, JDBC Connection 자체를
 * read-only로 설정해 SQL 키워드 검사를 우회하는 쓰기 시도까지 이중으로 막는다.
 */
@Service
@RequiredArgsConstructor
public class DbReadonlyQueryService {

    private static final int DEFAULT_MAX_ROWS = 50;
    private static final int HARD_MAX_ROWS = 500;

    private static final Pattern ALLOWED_STATEMENT = Pattern.compile("^\\s*(SELECT|EXPLAIN|WITH)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern FORBIDDEN_KEYWORD = Pattern.compile(
            "\\b(INSERT|UPDATE|DELETE|MERGE|ALTER|DROP|TRUNCATE|CREATE|GRANT|REVOKE|CALL|DO|COPY|VACUUM|"
                    + "BEGIN|COMMIT|ROLLBACK|SAVEPOINT|LOCK)\\b",
            Pattern.CASE_INSENSITIVE);

    private final DataSource dataSource;

    public Map<String, Object> query(Map<String, Object> params) {
        String sql = requiredString(params, "sql");
        int maxRows = optionalMaxRows(params);

        validate(sql);

        try (Connection connection = dataSource.getConnection()) {
            connection.setReadOnly(true);
            try (Statement statement = connection.createStatement()) {
                statement.setMaxRows(maxRows);
                boolean isResultSet = statement.execute(sql);
                if (!isResultSet) {
                    return Map.of(
                            "tool", "db.query.readonly",
                            "mock", false,
                            "rowCount", 0,
                            "rows", List.of(),
                            "note", "결과 집합을 반환하지 않는 statement입니다 (EXPLAIN 등은 정상적으로 결과 집합을 반환해야 합니다)"
                    );
                }
                try (ResultSet resultSet = statement.getResultSet()) {
                    List<Map<String, Object>> rows = toRows(resultSet);
                    return Map.of(
                            "tool", "db.query.readonly",
                            "mock", false,
                            "rowCount", rows.size(),
                            "rows", rows
                    );
                }
            }
        } catch (java.sql.SQLException exception) {
            throw new IllegalStateException("db.query.readonly 실행 실패: " + exception.getMessage(), exception);
        }
    }

    private void validate(String sql) {
        String trimmed = sql.trim();
        if (trimmed.contains(";") && trimmed.indexOf(';') != trimmed.length() - 1) {
            throw new IllegalArgumentException("한 번에 하나의 SQL statement만 허용됩니다");
        }
        if (!ALLOWED_STATEMENT.matcher(trimmed).find()) {
            throw new IllegalArgumentException("select/explain(with CTE 포함)만 허용됩니다: " + trimmed);
        }
        if (FORBIDDEN_KEYWORD.matcher(trimmed).find()) {
            throw new IllegalArgumentException("금지된 키워드가 포함된 SQL입니다 (write/DDL/transaction 제어 불가): " + trimmed);
        }
    }

    private List<Map<String, Object>> toRows(ResultSet resultSet) throws java.sql.SQLException {
        ResultSetMetaData metaData = resultSet.getMetaData();
        int columnCount = metaData.getColumnCount();
        List<Map<String, Object>> rows = new ArrayList<>();
        while (resultSet.next()) {
            Map<String, Object> row = new LinkedHashMap<>();
            for (int i = 1; i <= columnCount; i++) {
                row.put(metaData.getColumnLabel(i), resultSet.getObject(i));
            }
            rows.add(row);
        }
        return rows;
    }

    private String requiredString(Map<String, Object> params, String key) {
        Object value = params == null ? null : params.get(key);
        if (value == null || value.toString().isBlank()) {
            throw new IllegalArgumentException("필수 파라미터가 없습니다: " + key);
        }
        return value.toString();
    }

    private int optionalMaxRows(Map<String, Object> params) {
        Object value = params == null ? null : params.get("maxRows");
        if (value == null) {
            return DEFAULT_MAX_ROWS;
        }
        int requested = Integer.parseInt(value.toString());
        return Math.min(Math.max(requested, 1), HARD_MAX_ROWS);
    }
}
