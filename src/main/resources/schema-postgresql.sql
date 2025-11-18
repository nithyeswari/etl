-- Additional schema for local mode processing logs

CREATE TABLE IF NOT EXISTS processing_logs (
    id BIGSERIAL PRIMARY KEY,
    record_id BIGINT NOT NULL,
    record_key VARCHAR(255) NOT NULL,
    status VARCHAR(20) NOT NULL,
    stage VARCHAR(50) NOT NULL,
    attempt_number INTEGER NOT NULL,
    error_message TEXT,
    stack_trace TEXT,
    processing_time_ms BIGINT,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_processing_logs_record FOREIGN KEY (record_id) REFERENCES data_records(id)
);

CREATE INDEX IF NOT EXISTS idx_processing_logs_record_id ON processing_logs(record_id);
CREATE INDEX IF NOT EXISTS idx_processing_logs_status ON processing_logs(status);
CREATE INDEX IF NOT EXISTS idx_processing_logs_created_at ON processing_logs(created_at);

COMMENT ON TABLE processing_logs IS 'Logs all processing attempts including retries and failures';
COMMENT ON COLUMN processing_logs.status IS 'STARTED, SUCCESS, FAILED, or RETRYING';
COMMENT ON COLUMN processing_logs.stage IS 'Processing stage: EXTRACTION, TRANSFORMATION, FILE_WRITING, or COMPLETION';
