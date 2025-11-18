package com.etl.controller;

import com.etl.core.contract.Pipeline;
import com.etl.infrastructure.pipeline.PipelineOrchestrator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST controller for local ETL operations (without Kafka).
 * Updated to use new JDBC-based architecture with virtual threads.
 */
@RestController
@RequestMapping("/api/local-etl")
@RequiredArgsConstructor
@Slf4j
@Profile("local")
public class LocalEtlController {

    private final PipelineOrchestrator orchestrator;

    @Value("${etl.datasource.table-name:data_records}")
    private String defaultTableName;

    @Value("${etl.processing.parallelism:8}")
    private int parallelism;

    /**
     * Trigger manual ETL processing using new architecture.
     * Now uses virtual threads for better concurrency.
     */
    @PostMapping("/process")
    public ResponseEntity<Map<String, Object>> triggerProcessing() {
        log.info("Manual ETL processing triggered via API (new architecture)");

        try {
            var config = new PipelineOrchestrator.PipelineConfig(
                defaultTableName,
                "record_key",
                "json_data",
                "processed",
                100,
                PipelineOrchestrator.TransformationType.FLAT,
                null, // use default output directory
                parallelism,
                1000
            );

            var result = orchestrator.executePipeline(config);

            log.info("Local ETL completed: {} records processed, {} failed",
                result.recordsProcessed(), result.recordsFailed());

            return ResponseEntity.ok(Map.of(
                "status", "COMPLETED",
                "message", "ETL processing completed successfully",
                "recordsProcessed", result.recordsProcessed(),
                "recordsFailed", result.recordsFailed(),
                "durationMs", result.duration().toMillis(),
                "successRate", result.successRate()
            ));

        } catch (Pipeline.PipelineException e) {
            log.error("Local ETL processing failed", e);
            return ResponseEntity.internalServerError().body(Map.of(
                "status", "FAILED",
                "message", "ETL processing failed: " + e.getMessage(),
                "recordsProcessed", 0,
                "recordsFailed", 0
            ));
        }
    }

    /**
     * Trigger async processing (non-blocking).
     */
    @PostMapping("/process-async")
    public ResponseEntity<Map<String, String>> triggerProcessingAsync() {
        log.info("Async ETL processing triggered via API");

        var config = PipelineOrchestrator.PipelineConfig.defaults(defaultTableName);
        orchestrator.executePipelineAsync(config)
            .thenAccept(result ->
                log.info("Async local ETL completed: {} records processed", result.recordsProcessed())
            )
            .exceptionally(error -> {
                log.error("Async local ETL failed", error);
                return null;
            });

        return ResponseEntity.accepted().body(Map.of(
            "status", "STARTED",
            "message", "ETL processing has been triggered asynchronously"
        ));
    }

    /**
     * Get processing statistics.
     */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats() {
        int activePipelines = orchestrator.getActivePipelineCount();

        return ResponseEntity.ok(Map.of(
            "activePipelines", activePipelines,
            "architecture", "JDBC + Virtual Threads",
            "parallelism", parallelism
        ));
    }

    /**
     * Health check.
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        int activePipelines = orchestrator.getActivePipelineCount();

        return ResponseEntity.ok(Map.of(
            "status", "UP",
            "service", "local-etl",
            "architecture", "JDBC + Virtual Threads",
            "activePipelines", activePipelines,
            "parallelism", parallelism
        ));
    }
}
