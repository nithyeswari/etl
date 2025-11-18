-- Initial schema for ETL application
-- Compatible with both old JPA and new JDBC architecture

CREATE TABLE IF NOT EXISTS data_records (
    id BIGSERIAL PRIMARY KEY,
    record_key VARCHAR(255) UNIQUE NOT NULL,
    json_data TEXT NOT NULL,
    processed BOOLEAN DEFAULT FALSE NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at TIMESTAMP,
    processed_at TIMESTAMP,
    version BIGINT DEFAULT 0
);

-- Indexes for performance
CREATE INDEX IF NOT EXISTS idx_data_records_processed
    ON data_records(processed)
    WHERE processed = false;

CREATE INDEX IF NOT EXISTS idx_data_records_created_at
    ON data_records(created_at);

CREATE INDEX IF NOT EXISTS idx_data_records_record_key
    ON data_records(record_key);

-- Optional: Processing log table (if using logging)
CREATE TABLE IF NOT EXISTS processing_log (
    id BIGSERIAL PRIMARY KEY,
    record_id BIGINT REFERENCES data_records(id),
    status VARCHAR(50) NOT NULL,
    message TEXT,
    error_details TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_processing_log_record_id
    ON processing_log(record_id);

CREATE INDEX IF NOT EXISTS idx_processing_log_status
    ON processing_log(status);

CREATE INDEX IF NOT EXISTS idx_processing_log_created_at
    ON processing_log(created_at);

-- Comments for documentation
COMMENT ON TABLE data_records IS 'Source records containing JSON data for ETL processing';
COMMENT ON COLUMN data_records.record_key IS 'Unique identifier for the record';
COMMENT ON COLUMN data_records.json_data IS 'JSON payload to be processed';
COMMENT ON COLUMN data_records.processed IS 'Flag indicating if record has been processed';
COMMENT ON COLUMN data_records.processed_at IS 'Timestamp when record was processed';
