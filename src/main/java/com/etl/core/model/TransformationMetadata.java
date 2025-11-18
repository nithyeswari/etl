package com.etl.core.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * Metadata about the transformation process
 */
public record TransformationMetadata(
    Instant startTime,
    Instant endTime,
    int recordsProcessed,
    int recordsSkipped,
    Map<String, Object> statistics
) {
    public TransformationMetadata {
        if (statistics == null) {
            statistics = Map.of();
        }
    }

    public static TransformationMetadata empty() {
        return new TransformationMetadata(null, null, 0, 0, Map.of());
    }

    public static TransformationMetadata start() {
        return new TransformationMetadata(Instant.now(), null, 0, 0, Map.of());
    }

    public TransformationMetadata complete(int processed, int skipped) {
        return new TransformationMetadata(startTime, Instant.now(), processed, skipped, statistics);
    }

    public Duration duration() {
        if (startTime == null || endTime == null) {
            return Duration.ZERO;
        }
        return Duration.between(startTime, endTime);
    }
}
