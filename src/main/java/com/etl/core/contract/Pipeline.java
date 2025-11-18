package com.etl.core.contract;

import java.util.concurrent.CompletableFuture;

/**
 * Contract for ETL pipeline execution.
 * Orchestrates the flow: Extract -> Transform -> Load
 */
public interface Pipeline {

    /**
     * Execute the pipeline synchronously
     *
     * @return execution result
     * @throws PipelineException if execution fails
     */
    PipelineResult execute() throws PipelineException;

    /**
     * Execute the pipeline asynchronously using virtual threads
     *
     * @return future containing execution result
     */
    CompletableFuture<PipelineResult> executeAsync();

    /**
     * Stop the pipeline execution
     */
    void stop();

    /**
     * Get pipeline status
     *
     * @return current status
     */
    PipelineStatus getStatus();

    /**
     * Pipeline execution result
     */
    record PipelineResult(
        long recordsProcessed,
        long recordsFailed,
        java.time.Duration duration,
        java.util.Map<String, Object> statistics
    ) {
        public boolean isSuccessful() {
            return recordsFailed == 0;
        }

        public double successRate() {
            if (recordsProcessed == 0) return 0.0;
            return (double) (recordsProcessed - recordsFailed) / recordsProcessed * 100;
        }
    }

    /**
     * Pipeline status
     */
    enum PipelineStatus {
        IDLE,
        RUNNING,
        PAUSED,
        STOPPED,
        COMPLETED,
        FAILED
    }

    class PipelineException extends Exception {
        public PipelineException(String message) {
            super(message);
        }

        public PipelineException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
