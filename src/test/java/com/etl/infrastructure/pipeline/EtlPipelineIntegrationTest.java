package com.etl.infrastructure.pipeline;

import com.etl.core.contract.Pipeline;
import com.etl.infrastructure.datasource.DataSourceFactory;
import com.etl.infrastructure.transformation.TransformerFactory;
import com.etl.infrastructure.writer.WriterFactory;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test for the new ETL pipeline architecture.
 * Tests the complete flow: JDBC Extract → Transform → CSV Write
 */
@SpringBootTest
@ActiveProfiles("test")
class EtlPipelineIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    private DataSourceFactory dataSourceFactory;
    private TransformerFactory transformerFactory;
    private WriterFactory writerFactory;
    private Path tempOutputDir;

    @BeforeEach
    void setUp() throws IOException {
        // Create temporary output directory
        tempOutputDir = Files.createTempDirectory("etl-test-");

        // Initialize factories
        dataSourceFactory = new DataSourceFactory(jdbcTemplate);
        transformerFactory = new TransformerFactory(objectMapper);
        writerFactory = new WriterFactory(tempOutputDir.toString());

        // Create test table
        jdbcTemplate.execute("""
            CREATE TABLE IF NOT EXISTS test_data_records (
                id BIGSERIAL PRIMARY KEY,
                record_key VARCHAR(255) UNIQUE NOT NULL,
                json_data TEXT NOT NULL,
                processed BOOLEAN DEFAULT FALSE,
                created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                processed_at TIMESTAMP
            )
        """);

        // Insert test data
        jdbcTemplate.update("""
            INSERT INTO test_data_records (record_key, json_data, processed)
            VALUES (?, ?, ?)
            """,
            "user_001",
            """
            {
                "id": 1,
                "name": "John Doe",
                "email": "john@example.com",
                "age": 30
            }
            """,
            false
        );

        jdbcTemplate.update("""
            INSERT INTO test_data_records (record_key, json_data, processed)
            VALUES (?, ?, ?)
            """,
            "user_002",
            """
            {
                "id": 2,
                "name": "Jane Smith",
                "email": "jane@example.com",
                "age": 25
            }
            """,
            false
        );
    }

    @AfterEach
    void tearDown() throws IOException {
        // Clean up test table
        jdbcTemplate.execute("DROP TABLE IF EXISTS test_data_records");

        // Clean up output directory
        if (tempOutputDir != null && Files.exists(tempOutputDir)) {
            Files.walk(tempOutputDir)
                .sorted((a, b) -> b.compareTo(a)) // Delete files before directories
                .forEach(path -> {
                    try {
                        Files.delete(path);
                    } catch (IOException e) {
                        // Ignore
                    }
                });
        }
    }

    @Test
    void shouldExecuteCompletePipeline() throws Exception {
        // Given
        var dataSource = dataSourceFactory.createJdbcSource(
            new DataSourceFactory.DataSourceConfig(
                "test_data_records",
                "record_key",
                "json_data",
                "processed",
                100
            )
        );

        var transformer = transformerFactory.createJsonToFlatTransformer();
        var writer = writerFactory.createCsvWriter(tempOutputDir);

        var pipeline = EtlPipeline.builder()
            .dataSource(dataSource)
            .transformer(transformer)
            .writer(writer)
            .parallelism(4)
            .batchSize(10)
            .build();

        // When
        Pipeline.PipelineResult result = pipeline.execute();

        // Then
        assertThat(result.recordsProcessed()).isEqualTo(2);
        assertThat(result.recordsFailed()).isEqualTo(0);
        assertThat(result.isSuccessful()).isTrue();
        assertThat(result.successRate()).isEqualTo(100.0);
        assertThat(result.duration()).isNotNull();

        // Verify records marked as processed
        Long processedCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM test_data_records WHERE processed = true",
            Long.class
        );
        assertThat(processedCount).isEqualTo(2);

        // Verify CSV file created
        Path csvFile = tempOutputDir.resolve("data.csv");
        assertThat(Files.exists(csvFile)).isTrue();

        // Verify CSV content
        String content = Files.readString(csvFile);
        assertThat(content).contains("John Doe");
        assertThat(content).contains("Jane Smith");
    }

    @Test
    void shouldHandleEmptyDataSet() throws Exception {
        // Given - Mark all records as processed
        jdbcTemplate.update("UPDATE test_data_records SET processed = true");

        var dataSource = dataSourceFactory.createJdbcSource("test_data_records");
        var transformer = transformerFactory.createJsonToFlatTransformer();
        var writer = writerFactory.createCsvWriter(tempOutputDir);

        var pipeline = EtlPipeline.builder()
            .dataSource(dataSource)
            .transformer(transformer)
            .writer(writer)
            .build();

        // When
        Pipeline.PipelineResult result = pipeline.execute();

        // Then
        assertThat(result.recordsProcessed()).isEqualTo(0);
        assertThat(result.recordsFailed()).isEqualTo(0);
    }

    @Test
    void shouldExecuteAsynchronously() throws Exception {
        // Given
        var dataSource = dataSourceFactory.createJdbcSource("test_data_records");
        var transformer = transformerFactory.createJsonToFlatTransformer();
        var writer = writerFactory.createCsvWriter(tempOutputDir);

        var pipeline = EtlPipeline.builder()
            .dataSource(dataSource)
            .transformer(transformer)
            .writer(writer)
            .build();

        // When
        var futureResult = pipeline.executeAsync();

        // Then
        Pipeline.PipelineResult result = futureResult.get(); // Wait for completion
        assertThat(result.recordsProcessed()).isEqualTo(2);
        assertThat(result.isSuccessful()).isTrue();
    }

    @Test
    void shouldProcessWithHighParallelism() throws Exception {
        // Given - Insert more test data
        for (int i = 3; i <= 100; i++) {
            jdbcTemplate.update("""
                INSERT INTO test_data_records (record_key, json_data, processed)
                VALUES (?, ?, ?)
                """,
                "user_" + String.format("%03d", i),
                String.format("""
                {
                    "id": %d,
                    "name": "User %d",
                    "email": "user%d@example.com"
                }
                """, i, i, i),
                false
            );
        }

        var dataSource = dataSourceFactory.createJdbcSource("test_data_records");
        var transformer = transformerFactory.createJsonToFlatTransformer();
        var writer = writerFactory.createCsvWriter(tempOutputDir);

        var pipeline = EtlPipeline.builder()
            .dataSource(dataSource)
            .transformer(transformer)
            .writer(writer)
            .parallelism(16) // High parallelism
            .batchSize(10)
            .build();

        // When
        Instant start = Instant.now();
        Pipeline.PipelineResult result = pipeline.execute();
        Instant end = Instant.now();

        // Then
        assertThat(result.recordsProcessed()).isEqualTo(100);
        assertThat(result.recordsFailed()).isEqualTo(0);
        assertThat(result.isSuccessful()).isTrue();

        // Should be fast with parallel processing
        long durationMs = result.duration().toMillis();
        System.out.println("Processed 100 records in " + durationMs + "ms");
    }
}
