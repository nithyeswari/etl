package com.etl.core.contract;

import com.etl.core.model.TransformedData;

import java.nio.file.Path;

/**
 * Contract for writing transformed data to output.
 * Implementations can write to CSV, Parquet, JSON, databases, etc.
 */
public interface DataWriter extends AutoCloseable {

    /**
     * Write transformed data to output
     *
     * @param data the transformed data
     * @return result containing output location and statistics
     * @throws WriterException if writing fails
     */
    WriteResult write(TransformedData data) throws WriterException;

    /**
     * Write multiple transformed data sets in batch
     *
     * @param dataSet collection of transformed data
     * @return batch write result
     * @throws WriterException if writing fails
     */
    default BatchWriteResult writeBatch(java.util.Collection<TransformedData> dataSet) throws WriterException {
        var results = dataSet.stream()
                             .map(data -> {
                                 try {
                                     return write(data);
                                 } catch (WriterException e) {
                                     throw new RuntimeException(e);
                                 }
                             })
                             .toList();
        return new BatchWriteResult(results);
    }

    /**
     * Get the output format supported by this writer
     *
     * @return output format
     */
    OutputFormat getFormat();

    /**
     * Flush any buffered data
     *
     * @throws WriterException if flush fails
     */
    void flush() throws WriterException;

    /**
     * Result of a write operation
     */
    record WriteResult(
        Path outputPath,
        long rowsWritten,
        long bytesWritten,
        java.time.Duration duration
    ) {}

    /**
     * Result of a batch write operation
     */
    record BatchWriteResult(
        java.util.List<WriteResult> results
    ) {
        public long totalRowsWritten() {
            return results.stream().mapToLong(WriteResult::rowsWritten).sum();
        }

        public long totalBytesWritten() {
            return results.stream().mapToLong(WriteResult::bytesWritten).sum();
        }
    }

    /**
     * Supported output formats
     */
    enum OutputFormat {
        CSV,
        PARQUET,
        JSON,
        AVRO,
        ORC
    }

    class WriterException extends Exception {
        public WriterException(String message) {
            super(message);
        }

        public WriterException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
