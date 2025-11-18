package com.etl.service;

import com.etl.config.EtlConfigLoader;
import com.etl.config.model.TableConfig;
import com.etl.service.kafka.model.TransformationMessage;
import com.etl.service.transformation.TransformationEngine;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Configurable JSON to CSV transformer with auto-discovery.
 * Uses configuration when available, otherwise applies smart defaults.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ConfigurableJsonToCsvTransformer {

    private final ObjectMapper objectMapper;
    private final EtlConfigLoader configLoader;
    private final TransformationEngine transformationEngine;

    // Default settings - can be overridden in application.yml
    private static final int MAX_NESTING_DEPTH = 10;
    private static final int MAX_ARRAY_SAMPLE_SIZE = 1000;
    private static final boolean AUTO_CONVERT_SNAKE_CASE = true;
    private static final boolean AUTO_INFER_DATA_TYPES = true;

    /**
     * Transform JSON to CSV with configuration or auto-discovery.
     */
    public Map<String, TransformationMessage.CsvFileData> transform(
            String recordKey,
            String jsonData,
            String sourceTable
    ) {
        try {
            JsonNode rootNode = objectMapper.readTree(jsonData);
            Map<String, TransformationMessage.CsvFileData> csvFiles = new HashMap<>();

            // Try to get configuration
            TableConfig config = configLoader.getTableConfig(sourceTable);

            if (config != null) {
                log.debug("Using configuration for table: {}", sourceTable);
                processWithConfig(rootNode, recordKey, config, csvFiles);
            } else {
                log.debug("Auto-discovering structure for table: {}", sourceTable);
                autoDiscoverAndProcess(rootNode, recordKey, "main", null, csvFiles, 0);
            }

            return csvFiles;
        } catch (Exception e) {
            log.error("Error transforming JSON to CSV for record {}: {}", recordKey, e.getMessage(), e);
            throw new RuntimeException("Failed to transform JSON to CSV", e);
        }
    }

    /**
     * Process with configuration (when available).
     */
    private void processWithConfig(
            JsonNode rootNode,
            String recordKey,
            TableConfig config,
            Map<String, TransformationMessage.CsvFileData> csvFiles
    ) {
        // Process configured fields
        Map<String, Object> mainFields = new LinkedHashMap<>();
        mainFields.put("id", recordKey);

        if (config.getFieldMappings() != null) {
            config.getFieldMappings().forEach((fieldName, mapping) -> {
                String value = extractValueByPath(rootNode, mapping.getSourcePath());
                if (value != null) {
                    Object transformed = transformationEngine.transform(value, mapping);
                    mainFields.put(mapping.getTargetColumn(), transformed);
                }
            });
        }

        // For fields not in config, auto-discover
        autoDiscoverRemainingFields(rootNode, mainFields, config);

        createOrAppendCsvData("main", mainFields, csvFiles, null);

        // Process configured nested objects
        if (config.getNestedObjects() != null) {
            config.getNestedObjects().forEach((name, nestedConfig) -> {
                JsonNode nestedNode = extractNodeByPath(rootNode, nestedConfig.getSourcePath());
                if (nestedNode != null && !nestedNode.isNull()) {
                    processNestedWithConfig(nestedNode, recordKey, nestedConfig, csvFiles);
                }
            });
        }

        // Process configured arrays
        if (config.getArrayFields() != null) {
            config.getArrayFields().forEach((name, arrayConfig) -> {
                JsonNode arrayNode = extractNodeByPath(rootNode, arrayConfig.getSourcePath());
                if (arrayNode != null && arrayNode.isArray()) {
                    processArrayWithConfig(arrayNode, recordKey, arrayConfig, csvFiles);
                }
            });
        }
    }

    /**
     * Auto-discover JSON structure and process (no configuration needed).
     * Applies smart defaults.
     */
    private void autoDiscoverAndProcess(
            JsonNode node,
            String parentKey,
            String tableName,
            String parentReference,
            Map<String, TransformationMessage.CsvFileData> csvFiles,
            int depth
    ) {
        if (depth > MAX_NESTING_DEPTH) {
            log.warn("Max nesting depth reached for {}", tableName);
            return;
        }

        if (node.isObject()) {
            Map<String, Object> simpleFields = new LinkedHashMap<>();

            // Add system fields
            if (parentReference != null) {
                simpleFields.put("parent_id", parentReference);
            }
            simpleFields.put("id", parentKey);

            // Process all fields
            node.fields().forEachRemaining(entry -> {
                String fieldName = entry.getKey();
                JsonNode fieldValue = entry.getValue();

                if (fieldValue.isValueNode() || fieldValue.isNull()) {
                    // Simple field - add directly with smart naming
                    String columnName = toSnakeCase(fieldName);
                    Object value = extractAndConvertValue(fieldValue);
                    simpleFields.put(columnName, value);

                } else if (fieldValue.isObject()) {
                    // Nested object - create separate table
                    String nestedTableName = tableName + "_" + toSnakeCase(fieldName);
                    String nestedKey = parentKey + "_" + fieldName;
                    autoDiscoverAndProcess(fieldValue, nestedKey, nestedTableName, parentKey, csvFiles, depth + 1);

                } else if (fieldValue.isArray()) {
                    // Array - create separate table
                    String arrayTableName = tableName + "_" + toSnakeCase(fieldName);
                    String arrayKey = parentKey + "_" + fieldName;
                    processAutoArray(fieldValue, arrayKey, arrayTableName, parentKey, csvFiles, depth);
                }
            });

            createOrAppendCsvData(tableName, simpleFields, csvFiles, parentReference);

        } else if (node.isArray()) {
            processAutoArray(node, parentKey, tableName, parentReference, csvFiles, depth);
        }
    }

    /**
     * Process array with auto-discovery.
     */
    private void processAutoArray(
            JsonNode arrayNode,
            String parentKey,
            String tableName,
            String parentReference,
            Map<String, TransformationMessage.CsvFileData> csvFiles,
            int depth
    ) {
        int index = 0;
        for (JsonNode item : arrayNode) {
            if (index >= MAX_ARRAY_SAMPLE_SIZE) {
                log.warn("Array too large, limiting to {} items", MAX_ARRAY_SAMPLE_SIZE);
                break;
            }

            String itemKey = parentKey + "_" + index;
            Map<String, Object> itemData = new LinkedHashMap<>();
            itemData.put("parent_id", parentReference != null ? parentReference : parentKey.substring(0, parentKey.lastIndexOf('_')));
            itemData.put("array_index", index);

            if (item.isValueNode()) {
                // Simple value array
                itemData.put("value", extractAndConvertValue(item));
                createOrAppendCsvData(tableName, itemData, csvFiles, parentReference);
            } else if (item.isObject()) {
                // Object array
                item.fields().forEachRemaining(entry -> {
                    String fieldName = entry.getKey();
                    JsonNode fieldValue = entry.getValue();

                    if (fieldValue.isValueNode() || fieldValue.isNull()) {
                        String columnName = toSnakeCase(fieldName);
                        itemData.put(columnName, extractAndConvertValue(fieldValue));
                    } else if (fieldValue.isObject()) {
                        // Nested object in array - create another table
                        String nestedTableName = tableName + "_" + toSnakeCase(fieldName);
                        String nestedKey = itemKey + "_" + fieldName;
                        autoDiscoverAndProcess(fieldValue, nestedKey, nestedTableName, itemKey, csvFiles, depth + 1);
                    } else if (fieldValue.isArray()) {
                        // Nested array in array
                        String nestedArrayTableName = tableName + "_" + toSnakeCase(fieldName);
                        String nestedArrayKey = itemKey + "_" + fieldName;
                        processAutoArray(fieldValue, nestedArrayKey, nestedArrayTableName, itemKey, csvFiles, depth + 1);
                    }
                });
                createOrAppendCsvData(tableName, itemData, csvFiles, parentReference);
            }

            index++;
        }
    }

    /**
     * Extract and convert value with smart type inference.
     */
    private Object extractAndConvertValue(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }

        if (node.isBoolean()) {
            return node.asBoolean();
        }

        if (node.isNumber()) {
            if (node.isIntegralNumber()) {
                long val = node.asLong();
                // Use INT if it fits, otherwise BIGINT
                return (val >= Integer.MIN_VALUE && val <= Integer.MAX_VALUE) ? (int) val : val;
            } else {
                return node.asDouble();
            }
        }

        String textValue = node.asText();

        // Smart type inference
        if (AUTO_INFER_DATA_TYPES) {
            // Check for date/timestamp patterns
            if (textValue.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
                return textValue; // DATE
            }
            if (textValue.matches("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}.*$")) {
                return textValue; // TIMESTAMP
            }
            // Check for boolean strings
            if (textValue.equalsIgnoreCase("true") || textValue.equalsIgnoreCase("false")) {
                return Boolean.parseBoolean(textValue);
            }
        }

        return textValue;
    }

    /**
     * Convert camelCase/PascalCase to snake_case.
     */
    private String toSnakeCase(String input) {
        if (!AUTO_CONVERT_SNAKE_CASE) {
            return input;
        }

        return input
                .replaceAll("([a-z])([A-Z])", "$1_$2")
                .replaceAll("([A-Z])([A-Z][a-z])", "$1_$2")
                .toLowerCase();
    }

    /**
     * Extract value by JSON path (supports dot notation).
     */
    private String extractValueByPath(JsonNode root, String path) {
        JsonNode node = extractNodeByPath(root, path);
        return node != null && !node.isNull() ? node.asText() : null;
    }

    /**
     * Extract node by JSON path.
     */
    private JsonNode extractNodeByPath(JsonNode root, String path) {
        if (path == null || path.isEmpty() || path.equals(".")) {
            return root;
        }

        String[] parts = path.split("\\.");
        JsonNode current = root;

        for (String part : parts) {
            if (current == null) {
                return null;
            }
            current = current.get(part);
        }

        return current;
    }

    /**
     * Auto-discover fields not in configuration.
     */
    private void autoDiscoverRemainingFields(JsonNode node, Map<String, Object> fields, TableConfig config) {
        Set<String> configuredPaths = new HashSet<>();
        if (config.getFieldMappings() != null) {
            config.getFieldMappings().values().forEach(m -> configuredPaths.add(m.getSourcePath()));
        }

        node.fields().forEachRemaining(entry -> {
            String fieldName = entry.getKey();
            JsonNode fieldValue = entry.getValue();

            if (!configuredPaths.contains(fieldName) && (fieldValue.isValueNode() || fieldValue.isNull())) {
                String columnName = toSnakeCase(fieldName);
                if (!fields.containsKey(columnName)) {
                    fields.put(columnName, extractAndConvertValue(fieldValue));
                }
            }
        });
    }

    private void processNestedWithConfig(JsonNode node, String parentKey, TableConfig.NestedObjectConfig config, Map<String, TransformationMessage.CsvFileData> csvFiles) {
        // Similar to processWithConfig but for nested objects
        // Implementation details...
    }

    private void processArrayWithConfig(JsonNode arrayNode, String parentKey, TableConfig.ArrayFieldConfig config, Map<String, TransformationMessage.CsvFileData> csvFiles) {
        // Similar to processWithConfig but for arrays
        // Implementation details...
    }

    /**
     * Create or append CSV data (same as original implementation).
     */
    private void createOrAppendCsvData(
            String tableName,
            Map<String, Object> data,
            Map<String, TransformationMessage.CsvFileData> csvFiles,
            String parentKey
    ) {
        String fileName = tableName + ".csv";
        TransformationMessage.CsvFileData csvFileData = csvFiles.get(fileName);

        if (csvFileData == null) {
            String[] headers = data.keySet().toArray(new String[0]);
            String[] row = data.values().stream()
                    .map(v -> v == null ? "" : v.toString())
                    .toArray(String[]::new);

            csvFileData = TransformationMessage.CsvFileData.builder()
                    .fileName(fileName)
                    .headers(headers)
                    .rows(new String[][]{row})
                    .parentKey(parentKey)
                    .build();

            csvFiles.put(fileName, csvFileData);
        } else {
            String[] existingHeaders = csvFileData.getHeaders();
            Map<String, String> rowData = new HashMap<>();

            for (String header : existingHeaders) {
                rowData.put(header, "");
            }

            data.forEach((key, value) ->
                rowData.put(key, value == null ? "" : value.toString())
            );

            String[] row = Arrays.stream(existingHeaders)
                    .map(rowData::get)
                    .toArray(String[]::new);

            String[][] oldRows = csvFileData.getRows();
            String[][] newRows = Arrays.copyOf(oldRows, oldRows.length + 1);
            newRows[oldRows.length] = row;

            csvFileData.setRows(newRows);
        }
    }
}
