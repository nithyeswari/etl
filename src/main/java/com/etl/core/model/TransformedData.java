package com.etl.core.model;

import java.util.List;
import java.util.Map;

/**
 * Result of transformation containing structured data ready for output.
 * Supports both flat and hierarchical (nested) data structures.
 */
public record TransformedData(
    String tableName,
    List<Map<String, Object>> rows,
    Map<String, List<TransformedData>> nestedData,
    TransformationMetadata metadata
) {
    public TransformedData {
        if (tableName == null || tableName.isBlank()) {
            throw new IllegalArgumentException("Table name cannot be null or blank");
        }
        if (rows == null) {
            rows = List.of();
        }
        if (nestedData == null) {
            nestedData = Map.of();
        }
        if (metadata == null) {
            metadata = TransformationMetadata.empty();
        }
    }

    public static TransformedData of(String tableName, List<Map<String, Object>> rows) {
        return new TransformedData(tableName, rows, Map.of(), TransformationMetadata.empty());
    }

    public boolean hasRows() {
        return rows != null && !rows.isEmpty();
    }

    public boolean hasNestedData() {
        return nestedData != null && !nestedData.isEmpty();
    }

    public int totalRows() {
        return rows.size();
    }
}
