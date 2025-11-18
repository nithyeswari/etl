package com.etl.core.model;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

/**
 * Metadata associated with a data record.
 * Tracks processing information without modifying source data.
 */
public record RecordMetadata(
    String tableName,
    Instant processedAt,
    ProcessingStatus status,
    Map<String, Object> attributes
) {
    public RecordMetadata {
        if (attributes == null) {
            attributes = Map.of();
        }
    }

    public static RecordMetadata empty() {
        return new RecordMetadata(null, null, ProcessingStatus.PENDING, Map.of());
    }

    public static RecordMetadata forTable(String tableName) {
        return new RecordMetadata(tableName, null, ProcessingStatus.PENDING, Map.of());
    }

    public RecordMetadata withStatus(ProcessingStatus status) {
        return new RecordMetadata(tableName, Instant.now(), status, attributes);
    }

    public RecordMetadata withAttribute(String key, Object value) {
        var newAttrs = new java.util.HashMap<>(attributes);
        newAttrs.put(key, value);
        return new RecordMetadata(tableName, processedAt, status, Map.copyOf(newAttrs));
    }

    public <T> Optional<T> getAttribute(String key, Class<T> type) {
        return Optional.ofNullable(attributes.get(key))
                      .filter(type::isInstance)
                      .map(type::cast);
    }

    public enum ProcessingStatus {
        PENDING,
        IN_PROGRESS,
        COMPLETED,
        FAILED,
        SKIPPED
    }
}
