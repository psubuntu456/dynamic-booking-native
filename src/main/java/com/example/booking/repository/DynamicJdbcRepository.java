package com.example.booking.repository;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Iterator;

@Repository
public class DynamicJdbcRepository {

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper = new ObjectMapper();

    public DynamicJdbcRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void createTableIfNotExists(String tableName, JsonNode node) {
        StringBuilder ddl = new StringBuilder();
        ddl.append("CREATE TABLE IF NOT EXISTS `").append(tableName).append("` (");
        ddl.append("id BIGINT PRIMARY KEY AUTO_INCREMENT, created_at DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6), payload LONGTEXT");

        Iterator<String> it = node.fieldNames();
        while (it.hasNext()) {
            String name = it.next();
            var v = node.get(name);
            if (v.isObject() || v.isArray()) continue;
            String colType = sqlTypeForNode(v);
            ddl.append(", `").append(name).append("` ").append(colType);
        }

        ddl.append(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;");
        jdbc.execute(ddl.toString());
    }

    private String sqlTypeForNode(JsonNode v) {
        if (v.isInt() || v.isLong()) return "BIGINT";
        if (v.isNumber()) return "DOUBLE";
        if (v.isBoolean()) return "BOOLEAN";
        return "TEXT";
    }

    public void insertIntoTable(String tableName, JsonNode node) throws Exception {
        StringBuilder cols = new StringBuilder("payload");
        StringBuilder vals = new StringBuilder("?");

        java.util.List<Object> params = new java.util.ArrayList<>();
        params.add(mapper.writeValueAsString(node));

        Iterator<String> it = node.fieldNames();
        while (it.hasNext()) {
            String name = it.next();
            var v = node.get(name);
            if (v.isObject() || v.isArray()) continue;
            cols.append(", `").append(name).append("` ");
            vals.append(", ?");
            if (v.isNumber()) params.add(v.numberValue());
            else if (v.isBoolean()) params.add(v.booleanValue());
            else params.add(v.asText());
        }

        String sql = "INSERT INTO `" + tableName + "` (" + cols + ") VALUES (" + vals + ")";
        jdbc.update(sql, params.toArray());
    }
}
