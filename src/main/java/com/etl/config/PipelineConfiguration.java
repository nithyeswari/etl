package com.etl.config;

import com.etl.core.contract.DataSource;
import com.etl.core.contract.DataWriter;
import com.etl.core.contract.Pipeline;
import com.etl.core.contract.Transformer;
import com.etl.core.model.DataRecord;
import com.etl.infrastructure.datasource.DataSourceFactory;
import com.etl.infrastructure.pipeline.EtlPipeline;
import com.etl.infrastructure.pipeline.PipelineOrchestrator;
import com.etl.infrastructure.transformation.TransformerFactory;
import com.etl.infrastructure.writer.WriterFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;

/**
 * Configuration for ETL pipeline components.
 * Demonstrates how to wire together the pluggable architecture.
 */
@Configuration
public class PipelineConfiguration {

    @Value("${etl.datasource.table-name:data_records}")
    private String tableName;

    @Value("${etl.processing.parallelism:8}")
    private int parallelism;

    @Value("${etl.processing.batch-size:1000}")
    private int batchSize;

    @Value("${etl.output.directory:./output}")
    private String outputDirectory;

    @Value("${etl.transformation.extract-nested-arrays:false}")
    private boolean extractNestedArrays;

    /**
     * Example: Create a default pipeline bean (optional)
     * This shows how you can pre-configure a pipeline
     */
    @Bean
    public Pipeline defaultPipeline(
        DataSourceFactory dataSourceFactory,
        TransformerFactory transformerFactory,
        WriterFactory writerFactory
    ) {
        // Create components using factories
        DataSource<DataRecord> dataSource = dataSourceFactory.createJdbcSource(tableName);

        Transformer transformer = extractNestedArrays ?
            transformerFactory.createJsonTransformerWithNestedArrays() :
            transformerFactory.createJsonToFlatTransformer();

        DataWriter writer = writerFactory.createCsvWriter(Path.of(outputDirectory));

        // Build and return pipeline
        return EtlPipeline.builder()
            .dataSource(dataSource)
            .transformer(transformer)
            .writer(writer)
            .parallelism(parallelism)
            .batchSize(batchSize)
            .build();
    }

    /**
     * Example: Configure default pipeline config for orchestrator
     */
    @Bean
    public PipelineOrchestrator.PipelineConfig defaultPipelineConfig() {
        return new PipelineOrchestrator.PipelineConfig(
            tableName,
            "record_key",
            "json_data",
            "processed",
            100,
            extractNestedArrays ?
                PipelineOrchestrator.TransformationType.NESTED_ARRAYS :
                PipelineOrchestrator.TransformationType.FLAT,
            Path.of(outputDirectory),
            parallelism,
            batchSize
        );
    }
}
