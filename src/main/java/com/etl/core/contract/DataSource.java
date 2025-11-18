package com.etl.core.contract;

import com.etl.core.model.DataRecord;

import java.util.stream.Stream;

/**
 * Contract for data sources that provide records for processing.
 * Implementations can be JDBC, file-based, API-based, etc.
 *
 * This is a sealed interface in future Java versions for controlled extensibility.
 */
public interface DataSource<T> {

    /**
     * Stream unprocessed records for processing.
     * Uses virtual threads for efficient I/O operations.
     *
     * @return stream of unprocessed records
     */
    Stream<DataRecord> streamUnprocessed();

    /**
     * Stream records matching a filter criteria
     *
     * @param filter the filter to apply
     * @return stream of filtered records
     */
    Stream<DataRecord> streamFiltered(RecordFilter filter);

    /**
     * Mark a record as processed
     *
     * @param recordId the record ID to mark
     */
    void markAsProcessed(Long recordId);

    /**
     * Mark multiple records as processed in batch
     *
     * @param recordIds the record IDs to mark
     */
    void markAsProcessedBatch(java.util.Collection<Long> recordIds);

    /**
     * Get total count of unprocessed records
     *
     * @return count of unprocessed records
     */
    long countUnprocessed();

    /**
     * Get the source name/identifier
     *
     * @return source identifier
     */
    String getSourceIdentifier();

    /**
     * Functional interface for filtering records
     */
    @FunctionalInterface
    interface RecordFilter {
        boolean test(DataRecord record);
    }
}
