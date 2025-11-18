package com.etl.service;

import com.etl.service.kafka.model.TransformationMessage;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Service for transforming JSON data to CSV format.
 * Handles complex nested objects and arrays, flattening them into separate CSV files.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class JsonToCsvTransformer {

    private final ObjectMapper objectMapper;

    /**
     * Transform JSON data into multiple CSV files.
     * - Simple properties go into main CSV
     * - Complex objects go into separate CSVs linked by parent key
     * - Arrays/Lists go into separate CSVs with parent-child relationship
     *
     * @param recordKey unique identifier for the record
     * @param jsonData JSON string to transform
     * @return map of filename to CSV data
     */
    public Map<String, TransformationMessage.CsvFileData> transform(String recordKey, String jsonData) {
        try {
            JsonNode rootNode = objectMapper.readTree(jsonData);
            Map<String, TransformationMessage.CsvFileData> csvFiles = new HashMap<>();

            // Process root level
            processNode(rootNode, recordKey, "main", null, csvFiles, new HashMap<>());

            return csvFiles;
        } catch (Exception e) {
            log.error("Error transforming JSON to CSV for record {}: {}", recordKey, e.getMessage(), e);
            throw new RuntimeException("Failed to transform JSON to CSV", e);
        }
    }

    /**
     * Recursively process JSON nodes and generate CSV data.
     */
    private void processNode(
            JsonNode node,
            String parentKey,
            String tableName,
            String parentReference,
            Map<String, TransformationMessage.CsvFileData> csvFiles,
            Map<String, Object> parentData
    ) {
        if (node.isObject()) {
            processObject(node, parentKey, tableName, parentReference, csvFiles, parentData);
        } else if (node.isArray()) {
            processArray(node, parentKey, tableName, parentReference, csvFiles);
        }
    }

    /**
     * Process JSON object and extract simple fields for CSV.
     */
    private void processObject(
            JsonNode objectNode,
            String parentKey,
            String tableName,
            String parentReference,
            Map<String, TransformationMessage.CsvFileData> csvFiles,
            Map<String, Object> existingData
    ) {
        Map<String, Object> simpleFields = new LinkedHashMap<>(existingData);
        List<NestedField> nestedFields = new ArrayList<>();

        // Add parent reference if this is a child table
        if (parentReference != null) {
            simpleFields.put("parent_id", parentReference);
        }

        // Add primary key
        simpleFields.put("id", parentKey);

        // Separate simple fields from nested structures
        objectNode.fields().forEachRemaining(entry -> {
            String fieldName = entry.getKey();
            JsonNode fieldValue = entry.getValue();

            if (fieldValue.isValueNode() || fieldValue.isNull()) {
                simpleFields.put(fieldName, extractValue(fieldValue));
            } else if (fieldValue.isObject()) {
                nestedFields.add(new NestedField(fieldName, fieldValue, NestedType.OBJECT));
            } else if (fieldValue.isArray()) {
                nestedFields.add(new NestedField(fieldName, fieldValue, NestedType.ARRAY));
            }
        });

        // Create CSV for current level
        createOrAppendCsvData(tableName, simpleFields, csvFiles, parentReference);

        // Process nested fields
        for (NestedField nestedField : nestedFields) {
            String nestedTableName = tableName + "_" + nestedField.name;
            String nestedKey = parentKey + "_" + nestedField.name;

            if (nestedField.type == NestedType.OBJECT) {
                processNode(nestedField.value, nestedKey, nestedTableName, parentKey, csvFiles, new HashMap<>());
            } else {
                processNode(nestedField.value, nestedKey, nestedTableName, parentKey, csvFiles, new HashMap<>());
            }
        }
    }

    /**
     * Process JSON array and create separate CSV with index.
     */
    private void processArray(
            JsonNode arrayNode,
            String parentKey,
            String tableName,
            String parentReference,
            Map<String, TransformationMessage.CsvFileData> csvFiles
    ) {
        int index = 0;
        for (JsonNode item : arrayNode) {
            String itemKey = parentKey + "_" + index;
            Map<String, Object> itemData = new HashMap<>();
            itemData.put("array_index", index);

            if (item.isValueNode()) {
                itemData.put("value", extractValue(item));
                createOrAppendCsvData(tableName, itemData, csvFiles, parentKey);
            } else {
                processNode(item, itemKey, tableName, parentKey, csvFiles, itemData);
            }
            index++;
        }
    }

    /**
     * Extract value from JSON node.
     */
    private Object extractValue(JsonNode node) {
        if (node.isNull()) {
            return null;
        } else if (node.isBoolean()) {
            return node.asBoolean();
        } else if (node.isNumber()) {
            if (node.isInt() || node.isLong()) {
                return node.asLong();
            } else {
                return node.asDouble();
            }
        } else {
            return node.asText();
        }
    }

    /**
     * Create or append data to CSV file data structure.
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
            // First row - create headers and data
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
            // Append row - ensure column alignment
            String[] existingHeaders = csvFileData.getHeaders();
            Map<String, String> rowData = new HashMap<>();

            // Initialize all columns with empty values
            for (String header : existingHeaders) {
                rowData.put(header, "");
            }

            // Fill in values from data
            data.forEach((key, value) ->
                rowData.put(key, value == null ? "" : value.toString())
            );

            // Create row in correct order
            String[] row = Arrays.stream(existingHeaders)
                    .map(rowData::get)
                    .toArray(String[]::new);

            // Append row to existing rows
            String[][] oldRows = csvFileData.getRows();
            String[][] newRows = Arrays.copyOf(oldRows, oldRows.length + 1);
            newRows[oldRows.length] = row;

            csvFileData.setRows(newRows);
        }
    }

    private enum NestedType {
        OBJECT, ARRAY
    }

    private static class NestedField {
        String name;
        JsonNode value;
        NestedType type;

        NestedField(String name, JsonNode value, NestedType type) {
            this.name = name;
            this.value = value;
            this.type = type;
        }
    }
}
