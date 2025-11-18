package com.etl.infrastructure.pipeline;

import com.etl.core.contract.DataSource;
import com.etl.core.contract.DataWriter;
import com.etl.core.contract.Pipeline;
import com.etl.core.contract.Transformer;
import com.etl.core.model.DataRecord;
import com.etl.infrastructure.datasource.DataSourceFactory;
import com.etl.infrastructure.transformation.TransformerFactory;
import com.etl.infrastructure.writer.WriterFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Orchestrates multiple ETL pipelines.
 * Manages pipeline lifecycle and coordinates parallel execution.
 */
@Service
public class PipelineOrchestrator {

    private static final Logger logger = LoggerFactory.getLogger(PipelineOrchestrator.class);

    private final DataSourceFactory dataSourceFactory;
    private final TransformerFactory transformerFactory;
    private final WriterFactory writerFactory;

    private final List<Pipeline> activePipelines;

    public PipelineOrchestrator(
        DataSourceFactory dataSourceFactory,
        TransformerFactory transformerFactory,
        WriterFactory writerFactory
    ) {
        this.dataSourceFactory = dataSourceFactory;
        this.transformerFactory = transformerFactory;
        this.writerFactory = writerFactory;
        this.activePipelines = new ArrayList<>();
    }

    /**
     * Create and execute a simple pipeline
     */
    public Pipeline.PipelineResult executePipeline(PipelineConfig config) throws Pipeline.PipelineException {
        Pipeline pipeline = createPipeline(config);
        activePipelines.add(pipeline);

        try {
            return pipeline.execute();
        } finally {
            activePipelines.remove(pipeline);
        }
    }

    /**
     * Execute pipeline asynchronously
     */
    public CompletableFuture<Pipeline.PipelineResult> executePipelineAsync(PipelineConfig config) {
        Pipeline pipeline = createPipeline(config);
        activePipelines.add(pipeline);

        return pipeline.executeAsync()
            .whenComplete((result, error) -> activePipelines.remove(pipeline));
    }

    /**
     * Execute multiple pipelines in parallel
     */
    public List<Pipeline.PipelineResult> executeMultiplePipelines(List<PipelineConfig> configs) {
        logger.info("Executing {} pipelines in parallel", configs.size());

        List<CompletableFuture<Pipeline.PipelineResult>> futures = configs.stream()
            .map(this::executePipelineAsync)
            .toList();

        // Wait for all to complete
        CompletableFuture<Void> allOf = CompletableFuture.allOf(
            futures.toArray(new CompletableFuture[0])
        );

        allOf.join();

        // Collect results
        return futures.stream()
            .map(CompletableFuture::join)
            .toList();
    }

    /**
     * Create a pipeline from configuration
     */
    private Pipeline createPipeline(PipelineConfig config) {
        // Create data source
        DataSource<DataRecord> dataSource = dataSourceFactory.createJdbcSource(
            new DataSourceFactory.DataSourceConfig(
                config.tableName(),
                config.keyColumn(),
                config.jsonColumn(),
                config.processedColumn(),
                config.fetchSize()
            )
        );

        // Create transformer
        Transformer transformer = switch (config.transformationType()) {
            case FLAT -> transformerFactory.createJsonToFlatTransformer();
            case NESTED_ARRAYS -> transformerFactory.createJsonTransformerWithNestedArrays();
        };

        // Create writer
        DataWriter writer = writerFactory.createCsvWriter(
            config.outputDirectory() != null ? config.outputDirectory() : Path.of("./output")
        );

        // Build pipeline
        return EtlPipeline.builder()
            .dataSource(dataSource)
            .transformer(transformer)
            .writer(writer)
            .parallelism(config.parallelism())
            .batchSize(config.batchSize())
            .build();
    }

    /**
     * Stop all active pipelines
     */
    public void stopAll() {
        logger.info("Stopping all active pipelines");
        activePipelines.forEach(Pipeline::stop);
        activePipelines.clear();
    }

    /**
     * Get count of active pipelines
     */
    public int getActivePipelineCount() {
        return activePipelines.size();
    }

    /**
     * Pipeline configuration
     */
    public record PipelineConfig(
        String tableName,
        String keyColumn,
        String jsonColumn,
        String processedColumn,
        int fetchSize,
        TransformationType transformationType,
        Path outputDirectory,
        int parallelism,
        int batchSize
    ) {
        public PipelineConfig {
            if (tableName == null || tableName.isBlank()) {
                throw new IllegalArgumentException("tableName is required");
            }
            if (keyColumn == null) keyColumn = "record_key";
            if (jsonColumn == null) jsonColumn = "json_data";
            if (processedColumn == null) processedColumn = "processed";
            if (fetchSize <= 0) fetchSize = 100;
            if (transformationType == null) transformationType = TransformationType.FLAT;
            if (parallelism <= 0) parallelism = Runtime.getRuntime().availableProcessors();
            if (batchSize <= 0) batchSize = 1000;
        }

        public static PipelineConfig defaults(String tableName) {
            return new PipelineConfig(
                tableName,
                "record_key",
                "json_data",
                "processed",
                100,
                TransformationType.FLAT,
                Path.of("./output"),
                Runtime.getRuntime().availableProcessors(),
                1000
            );
        }
    }

    public enum TransformationType {
        FLAT,
        NESTED_ARRAYS
    }
}
