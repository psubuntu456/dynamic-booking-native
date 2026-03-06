package com.example.booking.processor;

import com.example.booking.repository.BookingRecord;
import com.example.booking.repository.BookingRecordRepository;
import com.example.booking.repository.DynamicJdbcRepository;
import com.example.booking.runtime.JavaSourceCompilerDynamicGenerator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;

@Component
public class DynamicSchemaProcessor {

    private final ObjectMapper mapper = new ObjectMapper();
    private final JavaSourceCompilerDynamicGenerator generator;
    private final BookingRecordRepository bookingRecordRepository;
    private final DynamicJdbcRepository dynamicJdbcRepository;

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    public DynamicSchemaProcessor(JavaSourceCompilerDynamicGenerator generator,
                                  BookingRecordRepository bookingRecordRepository,
                                  DynamicJdbcRepository dynamicJdbcRepository) {
        this.generator = generator;
        this.bookingRecordRepository = bookingRecordRepository;
        this.dynamicJdbcRepository = dynamicJdbcRepository;
    }

    public Map<String, Object> process(Map<String, Object> payload) {
        try {
            JsonNode node = mapper.valueToTree(payload);
            String schemaHash = computeSchemaHash(node);

            Class<?> dto = generator.generateForJson(node, "com.example.runtime.BookingDTO_" + schemaHash);
            Object bound = mapper.convertValue(node, dto);

            Set<ConstraintViolation<Object>> violations = validator.validate(bound);
            if (!violations.isEmpty()) {
                List<String> errs = new ArrayList<>();
                for (var v : violations) errs.add(v.getPropertyPath() + ": " + v.getMessage());
                return Map.of("status", "error", "errors", errs);
            }

            String tableName = "booking_" + schemaHash;
            dynamicJdbcRepository.createTableIfNotExists(tableName, node);
            dynamicJdbcRepository.insertIntoTable(tableName, node);

            BookingRecord record = new BookingRecord();
            record.setSchemaHash(schemaHash);
            record.setPayload(mapper.writeValueAsString(node));
            record.setCreatedAt(Instant.now());
            bookingRecordRepository.save(record);

            return Map.of("status", "ok", "schema", schemaHash, "table", tableName);
        } catch (Exception e) {
            return Map.of("status", "error", "message", e.getMessage());
        }
    }

    private String computeSchemaHash(JsonNode node) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-1");
        StringBuilder sb = new StringBuilder();
        List<String> fields = new ArrayList<>();
        node.fieldNames().forEachRemaining(fields::add);
        Collections.sort(fields);
        for (String f : fields) {
            JsonNode v = node.get(f);
            sb.append(f).append(':').append(typeOf(v)).append(';');
        }
        byte[] hash = md.digest(sb.toString().getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte b : Arrays.copyOf(hash, 6)) hex.append(String.format("%02x", b));
        return hex.toString();
    }

    private String typeOf(JsonNode v) {
        if (v.isObject()) return "object";
        if (v.isArray()) return "array";
        if (v.isNumber()) return "number";
        if (v.isBoolean()) return "boolean";
        return "string";
    }
}
