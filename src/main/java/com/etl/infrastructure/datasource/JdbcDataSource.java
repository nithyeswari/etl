package com.etl.infrastructure.datasource;

import com.etl.core.contract.DataSource;
import com.etl.core.model.DataRecord;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.stream.Stream;

/**
 * JDBC-based implementation of DataSource.
 * Uses JdbcTemplate for efficient database access without JPA overhead.
 * Supports streaming for large datasets.
 */
public class JdbcDataSource implements DataSource<DataRecord> {

    private final JdbcTemplate jdbcTemplate;
    private final String tableName;
    private final String keyColumn;
    private final String jsonColumn;
    private final String processedColumn;
    private final int fetchSize;

    public JdbcDataSource(
        JdbcTemplate jdbcTemplate,
        String tableName,
        String keyColumn,
        String jsonColumn,
        String processedColumn,
        int fetchSize
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.tableName = tableName;
        this.keyColumn = keyColumn;
        this.jsonColumn = jsonColumn;
        this.processedColumn = processedColumn;
        this.fetchSize = fetchSize;
    }

    @Override
    public Stream<DataRecord> streamUnprocessed() {
        String sql = String.format(
            "SELECT id, %s, %s, created_at FROM %s WHERE %s = false ORDER BY created_at ASC",
            keyColumn, jsonColumn, tableName, processedColumn
        );

        // Use stream() for efficient memory usage with large datasets
        return jdbcTemplate.queryForStream(sql, new DataRecordRowMapper());
    }

    @Override
    public Stream<DataRecord> streamFiltered(RecordFilter filter) {
        return streamUnprocessed().filter(filter::test);
    }

    @Override
    public void markAsProcessed(Long recordId) {
        String sql = String.format(
            "UPDATE %s SET %s = true, processed_at = ? WHERE id = ?",
            tableName, processedColumn
        );
        jdbcTemplate.update(sql, Timestamp.from(Instant.now()), recordId);
    }

    @Override
    public void markAsProcessedBatch(Collection<Long> recordIds) {
        if (recordIds == null || recordIds.isEmpty()) {
            return;
        }

        String sql = String.format(
            "UPDATE %s SET %s = true, processed_at = ? WHERE id = ANY(?)",
            tableName, processedColumn
        );

        var ids = recordIds.toArray(new Long[0]);
        jdbcTemplate.update(sql, Timestamp.from(Instant.now()), ids);
    }

    @Override
    public long countUnprocessed() {
        String sql = String.format(
            "SELECT COUNT(*) FROM %s WHERE %s = false",
            tableName, processedColumn
        );
        return jdbcTemplate.queryForObject(sql, Long.class);
    }

    @Override
    public String getSourceIdentifier() {
        return tableName;
    }

    /**
     * Row mapper for converting ResultSet to DataRecord
     */
    private static class DataRecordRowMapper implements RowMapper<DataRecord> {
        @Override
        public DataRecord mapRow(ResultSet rs, int rowNum) throws SQLException {
            Long id = rs.getLong("id");
            String recordKey = rs.getString(2);  // keyColumn
            String jsonData = rs.getString(3);   // jsonColumn
            Timestamp createdAt = rs.getTimestamp("created_at");

            Instant instant = createdAt != null ? createdAt.toInstant() : Instant.now();

            return DataRecord.of(id, recordKey, jsonData);
        }
    }

    /**
     * Builder for creating JdbcDataSource instances
     */
    public static class Builder {
        private JdbcTemplate jdbcTemplate;
        private String tableName;
        private String keyColumn = "record_key";
        private String jsonColumn = "json_data";
        private String processedColumn = "processed";
        private int fetchSize = 100;

        public Builder jdbcTemplate(JdbcTemplate jdbcTemplate) {
            this.jdbcTemplate = jdbcTemplate;
            return this;
        }

        public Builder tableName(String tableName) {
            this.tableName = tableName;
            return this;
        }

        public Builder keyColumn(String keyColumn) {
            this.keyColumn = keyColumn;
            return this;
        }

        public Builder jsonColumn(String jsonColumn) {
            this.jsonColumn = jsonColumn;
            return this;
        }

        public Builder processedColumn(String processedColumn) {
            this.processedColumn = processedColumn;
            return this;
        }

        public Builder fetchSize(int fetchSize) {
            this.fetchSize = fetchSize;
            return this;
        }

        public JdbcDataSource build() {
            if (jdbcTemplate == null) {
                throw new IllegalStateException("jdbcTemplate is required");
            }
            if (tableName == null || tableName.isBlank()) {
                throw new IllegalStateException("tableName is required");
            }
            return new JdbcDataSource(
                jdbcTemplate,
                tableName,
                keyColumn,
                jsonColumn,
                processedColumn,
                fetchSize
            );
        }
    }
}
