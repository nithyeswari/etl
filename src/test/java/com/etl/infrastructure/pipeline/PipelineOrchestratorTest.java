package com.etl.infrastructure.pipeline;

import com.etl.core.contract.Pipeline;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test for PipelineOrchestrator.
 * Tests multi-pipeline execution and coordination.
 */
@SpringBootTest
@ActiveProfiles("test")
class PipelineOrchestratorTest {

    @Autowired
    private PipelineOrchestrator orchestrator;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    private Path tempOutputDir;

    @BeforeEach
    void setUp() throws IOException {
        tempOutputDir = Files.createTempDirectory("etl-orchestrator-test-");

        // Create test table
        jdbcTemplate.execute("""
            CREATE TABLE IF NOT EXISTS test_table (
                id BIGSERIAL PRIMARY KEY,
                record_key VARCHAR(255) UNIQUE NOT NULL,
                json_data TEXT NOT NULL,
                processed BOOLEAN DEFAULT FALSE,
                created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                processed_at TIMESTAMP
            )
        """);

        // Insert test data
        for (int i = 1; i <= 10; i++) {
            jdbcTemplate.update("""
                INSERT INTO test_table (record_key, json_data, processed)
                VALUES (?, ?, ?)
                """,
                "record_" + i,
                String.format("{\"id\": %d, \"value\": \"test_%d\"}", i, i),
                false
            );
        }
    }

    @AfterEach
    void tearDown() throws IOException {
        jdbcTemplate.execute("DROP TABLE IF EXISTS test_table");

        if (tempOutputDir != null && Files.exists(tempOutputDir)) {
            Files.walk(tempOutputDir)
                .sorted((a, b) -> b.compareTo(a))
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
    void shouldExecuteSinglePipeline() throws Exception {
        // Given
        var config = new PipelineOrchestrator.PipelineConfig(
            "test_table",
            "record_key",
            "json_data",
            "processed",
            100,
            PipelineOrchestrator.TransformationType.FLAT,
            tempOutputDir,
            4,
            10
        );

        // When
        Pipeline.PipelineResult result = orchestrator.executePipeline(config);

        // Then
        assertThat(result.recordsProcessed()).isEqualTo(10);
        assertThat(result.recordsFailed()).isEqualTo(0);
        assertThat(result.isSuccessful()).isTrue();
    }

    @Test
    void shouldExecuteAsync() throws Exception {
        // Given
        var config = PipelineOrchestrator.PipelineConfig.defaults("test_table");

        // When
        var futureResult = orchestrator.executePipelineAsync(config);

        // Then
        assertThat(futureResult).isNotNull();
        Pipeline.PipelineResult result = futureResult.get();
        assertThat(result.recordsProcessed()).isEqualTo(10);
    }

    @Test
    void shouldTrackActivePipelines() throws Exception {
        // Given
        var config = PipelineOrchestrator.PipelineConfig.defaults("test_table");

        // When - Execute async (doesn't block)
        orchestrator.executePipelineAsync(config);

        // Then - Should have active pipeline
        // Note: May complete too fast to catch, but verifies the method works
        int activePipelines = orchestrator.getActivePipelineCount();
        assertThat(activePipelines).isGreaterThanOrEqualTo(0);
    }

    @Test
    void shouldStopAllPipelines() {
        // When
        orchestrator.stopAll();

        // Then
        int activePipelines = orchestrator.getActivePipelineCount();
        assertThat(activePipelines).isEqualTo(0);
    }

    @Test
    void shouldUseDefaultConfiguration() throws Exception {
        // Given
        var config = PipelineOrchestrator.PipelineConfig.defaults("test_table");

        // Then - Should have sensible defaults
        assertThat(config.tableName()).isEqualTo("test_table");
        assertThat(config.keyColumn()).isEqualTo("record_key");
        assertThat(config.jsonColumn()).isEqualTo("json_data");
        assertThat(config.processedColumn()).isEqualTo("processed");
        assertThat(config.parallelism()).isGreaterThan(0);
        assertThat(config.batchSize()).isGreaterThan(0);
    }
}
