package com.etl.api;

import com.etl.core.contract.Pipeline;
import com.etl.infrastructure.pipeline.PipelineOrchestrator;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * REST API for triggering ETL pipelines.
 * Uses virtual threads for non-blocking request handling.
 */
@RestController
@RequestMapping("/api/v1/etl")
public class EtlRestController {

    private final PipelineOrchestrator orchestrator;

    public EtlRestController(PipelineOrchestrator orchestrator) {
        this.orchestrator = orchestrator;
    }

    /**
     * Execute ETL pipeline for a single table
     */
    @PostMapping("/execute")
    public ResponseEntity<PipelineResponse> executePipeline(@RequestBody PipelineRequest request) {
        try {
            var config = createConfig(request);
            var result = orchestrator.executePipeline(config);

            return ResponseEntity.ok(new PipelineResponse(
                true,
                "Pipeline completed successfully",
                result.recordsProcessed(),
                result.recordsFailed(),
                result.duration().toMillis(),
                result.successRate()
            ));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                .body(new PipelineResponse(false, e.getMessage(), 0, 0, 0, 0.0));
        }
    }

    /**
     * Execute ETL pipeline asynchronously
     */
    @PostMapping("/execute-async")
    public ResponseEntity<AsyncResponse> executePipelineAsync(@RequestBody PipelineRequest request) {
        var config = createConfig(request);
        CompletableFuture<Pipeline.PipelineResult> future = orchestrator.executePipelineAsync(config);

        return ResponseEntity.accepted()
            .body(new AsyncResponse(true, "Pipeline execution started", null));
    }

    /**
     * Execute multiple pipelines in parallel
     */
    @PostMapping("/execute-batch")
    public ResponseEntity<BatchResponse> executeBatch(@RequestBody List<PipelineRequest> requests) {
        try {
            var configs = requests.stream()
                .map(this::createConfig)
                .toList();

            var results = orchestrator.executeMultiplePipelines(configs);

            long totalProcessed = results.stream().mapToLong(Pipeline.PipelineResult::recordsProcessed).sum();
            long totalFailed = results.stream().mapToLong(Pipeline.PipelineResult::recordsFailed).sum();

            return ResponseEntity.ok(new BatchResponse(
                true,
                "Batch execution completed",
                results.size(),
                totalProcessed,
                totalFailed
            ));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                .body(new BatchResponse(false, e.getMessage(), 0, 0, 0));
        }
    }

    /**
     * Get status of active pipelines
     */
    @GetMapping("/status")
    public ResponseEntity<StatusResponse> getStatus() {
        return ResponseEntity.ok(new StatusResponse(
            orchestrator.getActivePipelineCount()
        ));
    }

    /**
     * Stop all active pipelines
     */
    @PostMapping("/stop")
    public ResponseEntity<Void> stopAll() {
        orchestrator.stopAll();
        return ResponseEntity.ok().build();
    }

    private PipelineOrchestrator.PipelineConfig createConfig(PipelineRequest request) {
        return new PipelineOrchestrator.PipelineConfig(
            request.tableName(),
            request.keyColumn(),
            request.jsonColumn(),
            request.processedColumn(),
            request.fetchSize() > 0 ? request.fetchSize() : 100,
            request.extractNestedArrays() ?
                PipelineOrchestrator.TransformationType.NESTED_ARRAYS :
                PipelineOrchestrator.TransformationType.FLAT,
            request.outputDirectory() != null ? Path.of(request.outputDirectory()) : null,
            request.parallelism() > 0 ? request.parallelism() : Runtime.getRuntime().availableProcessors(),
            request.batchSize() > 0 ? request.batchSize() : 1000
        );
    }

    // DTOs
    public record PipelineRequest(
        String tableName,
        String keyColumn,
        String jsonColumn,
        String processedColumn,
        int fetchSize,
        boolean extractNestedArrays,
        String outputDirectory,
        int parallelism,
        int batchSize
    ) {}

    public record PipelineResponse(
        boolean success,
        String message,
        long recordsProcessed,
        long recordsFailed,
        long durationMs,
        double successRate
    ) {}

    public record AsyncResponse(
        boolean success,
        String message,
        String taskId
    ) {}

    public record BatchResponse(
        boolean success,
        String message,
        int pipelinesExecuted,
        long totalProcessed,
        long totalFailed
    ) {}

    public record StatusResponse(
        int activePipelines
    ) {}
}
