package com.etl.infrastructure.transformation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.*;

/**
 * Flattens nested JSON structures into flat key-value maps.
 * Uses Java 21 features for efficient processing.
 */
public class JsonFlattener {

    private final ObjectMapper objectMapper;
    private final String delimiter;
    private final int maxDepth;

    public JsonFlattener(ObjectMapper objectMapper, String delimiter, int maxDepth) {
        this.objectMapper = objectMapper;
        this.delimiter = delimiter;
        this.maxDepth = maxDepth;
    }

    public JsonFlattener(ObjectMapper objectMapper) {
        this(objectMapper, "_", 10);
    }

    /**
     * Flatten JSON string into a map
     */
    public Map<String, Object> flatten(String json) throws Exception {
        JsonNode root = objectMapper.readTree(json);
        Map<String, Object> flattened = new LinkedHashMap<>();
        flatten(root, "", flattened, 0);
        return flattened;
    }

    /**
     * Flatten JSON into multiple rows (for arrays)
     */
    public List<Map<String, Object>> flattenToRows(String json) throws Exception {
        JsonNode root = objectMapper.readTree(json);

        if (root.isArray()) {
            List<Map<String, Object>> rows = new ArrayList<>();
            for (JsonNode element : root) {
                Map<String, Object> row = new LinkedHashMap<>();
                flatten(element, "", row, 0);
                rows.add(row);
            }
            return rows;
        } else {
            return List.of(flatten(json));
        }
    }

    /**
     * Recursive flattening with depth control
     */
    private void flatten(JsonNode node, String prefix, Map<String, Object> result, int depth) {
        if (depth > maxDepth) {
            result.put(prefix.isEmpty() ? "data" : prefix, node.toString());
            return;
        }

        switch (node.getNodeType()) {
            case OBJECT -> {
                var fields = node.fields();
                while (fields.hasNext()) {
                    var field = fields.next();
                    String key = prefix.isEmpty() ? field.getKey() : prefix + delimiter + field.getKey();
                    flatten(field.getValue(), key, result, depth + 1);
                }
            }
            case ARRAY -> {
                // For arrays, create separate columns for each element
                int index = 0;
                for (JsonNode element : node) {
                    String key = prefix + delimiter + index;
                    flatten(element, key, result, depth + 1);
                    index++;
                }
            }
            case STRING -> result.put(prefix, node.asText());
            case NUMBER -> {
                if (node.isIntegralNumber()) {
                    result.put(prefix, node.asLong());
                } else {
                    result.put(prefix, node.asDouble());
                }
            }
            case BOOLEAN -> result.put(prefix, node.asBoolean());
            case NULL -> result.put(prefix, null);
            default -> result.put(prefix, node.toString());
        }
    }

    /**
     * Extract nested arrays as separate datasets
     */
    public record NestedArrays(
        Map<String, Object> mainRow,
        Map<String, List<Map<String, Object>>> arrays
    ) {}

    public NestedArrays extractNestedArrays(String json) throws Exception {
        JsonNode root = objectMapper.readTree(json);
        Map<String, Object> mainRow = new LinkedHashMap<>();
        Map<String, List<Map<String, Object>>> arrays = new LinkedHashMap<>();

        extractWithArrays(root, "", mainRow, arrays, 0);

        return new NestedArrays(mainRow, arrays);
    }

    private void extractWithArrays(
        JsonNode node,
        String prefix,
        Map<String, Object> mainRow,
        Map<String, List<Map<String, Object>>> arrays,
        int depth
    ) {
        if (depth > maxDepth) {
            mainRow.put(prefix.isEmpty() ? "data" : prefix, node.toString());
            return;
        }

        switch (node.getNodeType()) {
            case OBJECT -> {
                var fields = node.fields();
                while (fields.hasNext()) {
                    var field = fields.next();
                    String key = prefix.isEmpty() ? field.getKey() : prefix + delimiter + field.getKey();
                    extractWithArrays(field.getValue(), key, mainRow, arrays, depth + 1);
                }
            }
            case ARRAY -> {
                // Extract array as separate dataset
                List<Map<String, Object>> arrayRows = new ArrayList<>();
                for (JsonNode element : node) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    flatten(element, "", row, 0);
                    arrayRows.add(row);
                }
                arrays.put(prefix, arrayRows);
            }
            case STRING -> mainRow.put(prefix, node.asText());
            case NUMBER -> {
                if (node.isIntegralNumber()) {
                    mainRow.put(prefix, node.asLong());
                } else {
                    mainRow.put(prefix, node.asDouble());
                }
            }
            case BOOLEAN -> mainRow.put(prefix, node.asBoolean());
            case NULL -> mainRow.put(prefix, null);
            default -> mainRow.put(prefix, node.toString());
        }
    }
}
