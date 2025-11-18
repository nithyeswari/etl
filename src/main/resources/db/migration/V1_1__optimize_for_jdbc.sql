-- Optimizations for JDBC-based ETL processing
-- These changes improve performance for the new architecture

-- Add partial index for better performance on unprocessed records
-- This replaces the previous index with a more efficient partial index
DROP INDEX IF EXISTS idx_data_records_processed;

CREATE INDEX idx_data_records_unprocessed
    ON data_records(created_at, id)
    WHERE processed = false;

-- Add statistics target for query planner optimization
ALTER TABLE data_records ALTER COLUMN processed SET STATISTICS 1000;
ALTER TABLE data_records ALTER COLUMN created_at SET STATISTICS 1000;

-- Optional: Add table for tracking ETL runs
CREATE TABLE IF NOT EXISTS etl_execution_log (
    id BIGSERIAL PRIMARY KEY,
    table_name VARCHAR(255) NOT NULL,
    records_processed BIGINT NOT NULL DEFAULT 0,
    records_failed BIGINT NOT NULL DEFAULT 0,
    duration_ms BIGINT NOT NULL,
    success_rate DECIMAL(5,2),
    started_at TIMESTAMP NOT NULL,
    completed_at TIMESTAMP,
    status VARCHAR(50) NOT NULL,
    error_message TEXT,
    configuration JSONB
);

CREATE INDEX idx_etl_execution_log_table_name
    ON etl_execution_log(table_name);

CREATE INDEX idx_etl_execution_log_started_at
    ON etl_execution_log(started_at DESC);

COMMENT ON TABLE etl_execution_log IS 'Audit log for ETL pipeline executions';

-- Analyze tables for updated statistics
ANALYZE data_records;
