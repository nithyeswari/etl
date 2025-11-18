package com.etl.infrastructure.pipeline;

import com.etl.core.contract.DataSource;
import com.etl.core.contract.DataWriter;
import com.etl.core.contract.Pipeline;
import com.etl.core.contract.Transformer;
import com.etl.core.model.DataRecord;
import com.etl.core.model.TransformedData;
import com.etl.infrastructure.parallel.ParallelStreamProcessor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Main ETL pipeline implementation with parallel processing support.
 * Orchestrates: Extract (DataSource) -> Transform (Transformer) -> Load (DataWriter)
 */
public class EtlPipeline implements Pipeline {

    private static final Logger logger = LoggerFactory.getLogger(EtlPipeline.class);

    private final DataSource<DataRecord> dataSource;
    private final Transformer transformer;
    private final DataWriter writer;
    private final ParallelStreamProcessor<DataRecord, TransformedData> processor;
    private final int batchSize;

    private final AtomicReference<PipelineStatus> status;
    private final AtomicLong recordsProcessed;
    private final AtomicLong recordsFailed;

    public EtlPipeline(
        DataSource<DataRecord> dataSource,
        Transformer transformer,
        DataWriter writer,
        int parallelism,
        int batchSize
    ) {
        this.dataSource = dataSource;
        this.transformer = transformer;
        this.writer = writer;
        this.processor = new ParallelStreamProcessor<>(parallelism, batchSize);
        this.batchSize = batchSize;
        this.status = new AtomicReference<>(PipelineStatus.IDLE);
        this.recordsProcessed = new AtomicLong(0);
        this.recordsFailed = new AtomicLong(0);
    }

    @Override
    public PipelineResult execute() throws PipelineException {
        logger.info("Starting ETL pipeline execution");
        status.set(PipelineStatus.RUNNING);
        Instant start = Instant.now();

        try {
            // Stream records from data source
            var recordStream = dataSource.streamUnprocessed();

            // Process in parallel: Transform -> Write
            var result = processor.processWithResult(
                recordStream,
                this::processRecord
            );

            // Update counters
            recordsProcessed.set(result.successes().size());
            recordsFailed.set(result.failures().size());

            // Mark successful records as processed
            List<Long> processedIds = result.successes().stream()
                .map(TransformedData::metadata)
                .map(meta -> meta.getAttribute("recordId", Long.class).orElse(null))
                .filter(id -> id != null)
                .toList();

            if (!processedIds.isEmpty()) {
                dataSource.markAsProcessedBatch(processedIds);
            }

            // Log failures
            result.failures().forEach(error ->
                logger.error("Failed to process record: {}", error.item().recordKey(), error.error())
            );

            Duration duration = Duration.between(start, Instant.now());
            status.set(PipelineStatus.COMPLETED);

            Map<String, Object> statistics = new HashMap<>();
            statistics.put("successRate", result.successRate());
            statistics.put("throughput", recordsProcessed.get() / Math.max(duration.toSeconds(), 1));

            logger.info("Pipeline completed: {} records processed, {} failed in {}",
                recordsProcessed.get(), recordsFailed.get(), duration);

            return new PipelineResult(
                recordsProcessed.get(),
                recordsFailed.get(),
                duration,
                statistics
            );

        } catch (Exception e) {
            status.set(PipelineStatus.FAILED);
            throw new PipelineException("Pipeline execution failed", e);
        } finally {
            try {
                writer.close();
            } catch (Exception e) {
                logger.error("Error closing writer", e);
            }
        }
    }

    @Override
    public CompletableFuture<PipelineResult> executeAsync() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return execute();
            } catch (PipelineException e) {
                throw new RuntimeException(e);
            }
        });
    }

    @Override
    public void stop() {
        logger.info("Stopping pipeline");
        status.set(PipelineStatus.STOPPED);
        processor.shutdown();
    }

    @Override
    public PipelineStatus getStatus() {
        return status.get();
    }

    /**
     * Process a single record: Transform -> Write
     */
    private TransformedData processRecord(DataRecord record) {
        try {
            // Transform
            TransformedData transformed = transformer.transform(record);

            // Add record ID to metadata for later batch update
            transformed = new TransformedData(
                transformed.tableName(),
                transformed.rows(),
                transformed.nestedData(),
                transformed.metadata()
            );

            // Write
            writer.write(transformed);

            return transformed;

        } catch (Exception e) {
            logger.error("Error processing record {}: {}", record.recordKey(), e.getMessage());
            throw new RuntimeException("Failed to process record: " + record.recordKey(), e);
        }
    }

    /**
     * Builder for creating EtlPipeline instances
     */
    public static class Builder {
        private DataSource<DataRecord> dataSource;
        private Transformer transformer;
        private DataWriter writer;
        private int parallelism = Runtime.getRuntime().availableProcessors();
        private int batchSize = 1000;

        public Builder dataSource(DataSource<DataRecord> dataSource) {
            this.dataSource = dataSource;
            return this;
        }

        public Builder transformer(Transformer transformer) {
            this.transformer = transformer;
            return this;
        }

        public Builder writer(DataWriter writer) {
            this.writer = writer;
            return this;
        }

        public Builder parallelism(int parallelism) {
            this.parallelism = parallelism;
            return this;
        }

        public Builder batchSize(int batchSize) {
            this.batchSize = batchSize;
            return this;
        }

        public EtlPipeline build() {
            if (dataSource == null) {
                throw new IllegalStateException("dataSource is required");
            }
            if (transformer == null) {
                throw new IllegalStateException("transformer is required");
            }
            if (writer == null) {
                throw new IllegalStateException("writer is required");
            }

            return new EtlPipeline(dataSource, transformer, writer, parallelism, batchSize);
        }
    }

    public static Builder builder() {
        return new Builder();
    }
}
