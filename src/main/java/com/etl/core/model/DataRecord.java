package com.etl.core.model;

import java.time.Instant;

/**
 * Immutable record representing a source data record with JSON payload.
 * Uses Java 21 record feature for concise, immutable data carriers.
 */
public record DataRecord(
    Long id,
    String recordKey,
    String jsonData,
    Instant createdAt,
    RecordMetadata metadata
) {
    /**
     * Compact constructor for validation
     */
    public DataRecord {
        if (recordKey == null || recordKey.isBlank()) {
            throw new IllegalArgumentException("Record key cannot be null or blank");
        }
        if (jsonData == null || jsonData.isBlank()) {
            throw new IllegalArgumentException("JSON data cannot be null or blank");
        }
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (metadata == null) {
            metadata = RecordMetadata.empty();
        }
    }

    /**
     * Factory method for creating a new record
     */
    public static DataRecord of(Long id, String recordKey, String jsonData) {
        return new DataRecord(id, recordKey, jsonData, Instant.now(), RecordMetadata.empty());
    }

    /**
     * Creates a copy with updated metadata
     */
    public DataRecord withMetadata(RecordMetadata metadata) {
        return new DataRecord(id, recordKey, jsonData, createdAt, metadata);
    }
}
