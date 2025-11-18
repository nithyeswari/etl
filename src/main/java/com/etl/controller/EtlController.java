package com.etl.controller;

import com.etl.core.contract.Pipeline;
import com.etl.infrastructure.pipeline.PipelineOrchestrator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Path;
import java.util.Map;

/**
 * REST controller for ETL operations.
 * Updated to use new JDBC-based architecture with virtual threads.
 * Only loaded when NOT in local profile (i.e., Kafka mode).
 */
@RestController
@RequestMapping("/api/etl")
@RequiredArgsConstructor
@Slf4j
@org.springframework.context.annotation.Profile("!local")
public class EtlController {

    private final PipelineOrchestrator orchestrator;

    @Value("${etl.datasource.table-name:data_records}")
    private String defaultTableName;

    /**
     * Trigger manual ETL extraction using new architecture.
     * Now uses PipelineOrchestrator for better performance and concurrency.
     */
    @PostMapping("/extract")
    public ResponseEntity<Map<String, Object>> triggerExtraction() {
        log.info("Manual extraction triggered via API (new architecture)");

        try {
            // Use new pipeline orchestrator
            var config = PipelineOrchestrator.PipelineConfig.defaults(defaultTableName);
            var result = orchestrator.executePipeline(config);

            log.info("ETL completed: {} records processed, {} failed in {}",
                result.recordsProcessed(), result.recordsFailed(), result.duration());

            return ResponseEntity.ok(Map.of(
                "status", "COMPLETED",
                "message", "Data extraction completed successfully",
                "recordsProcessed", result.recordsProcessed(),
                "recordsFailed", result.recordsFailed(),
                "durationMs", result.duration().toMillis(),
                "successRate", result.successRate()
            ));

        } catch (Pipeline.PipelineException e) {
            log.error("ETL pipeline failed", e);
            return ResponseEntity.internalServerError().body(Map.of(
                "status", "FAILED",
                "message", "Data extraction failed: " + e.getMessage(),
                "recordsProcessed", 0,
                "recordsFailed", 0
            ));
        }
    }

    /**
     * Trigger async extraction (non-blocking)
     */
    @PostMapping("/extract-async")
    public ResponseEntity<Map<String, String>> triggerExtractionAsync() {
        log.info("Async extraction triggered via API");

        var config = PipelineOrchestrator.PipelineConfig.defaults(defaultTableName);
        orchestrator.executePipelineAsync(config)
            .thenAccept(result ->
                log.info("Async ETL completed: {} records processed", result.recordsProcessed())
            )
            .exceptionally(error -> {
                log.error("Async ETL failed", error);
                return null;
            });

        return ResponseEntity.accepted().body(Map.of(
            "status", "STARTED",
            "message", "Data extraction has been triggered asynchronously"
        ));
    }

    /**
     * Health check endpoint.
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        int activePipelines = orchestrator.getActivePipelineCount();
        return ResponseEntity.ok(Map.of(
            "status", "UP",
            "service", "json-to-csv-etl",
            "architecture", "JDBC + Virtual Threads",
            "activePipelines", activePipelines
        ));
    }
}
