package com.etl.infrastructure.datasource;

import com.etl.core.contract.DataSource;
import com.etl.core.model.DataRecord;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Factory for creating DataSource instances.
 * Provides pluggability for different data source types.
 */
@Component
public class DataSourceFactory {

    private final JdbcTemplate jdbcTemplate;

    public DataSourceFactory(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Create a JDBC data source with default configuration
     */
    public DataSource<DataRecord> createJdbcSource(String tableName) {
        return new JdbcDataSource.Builder()
            .jdbcTemplate(jdbcTemplate)
            .tableName(tableName)
            .build();
    }

    /**
     * Create a JDBC data source with custom configuration
     */
    public DataSource<DataRecord> createJdbcSource(DataSourceConfig config) {
        return new JdbcDataSource.Builder()
            .jdbcTemplate(jdbcTemplate)
            .tableName(config.tableName())
            .keyColumn(config.keyColumn())
            .jsonColumn(config.jsonColumn())
            .processedColumn(config.processedColumn())
            .fetchSize(config.fetchSize())
            .build();
    }

    /**
     * Configuration record for data source
     */
    public record DataSourceConfig(
        String tableName,
        String keyColumn,
        String jsonColumn,
        String processedColumn,
        int fetchSize
    ) {
        public DataSourceConfig {
            if (tableName == null || tableName.isBlank()) {
                throw new IllegalArgumentException("tableName cannot be null or blank");
            }
            if (keyColumn == null) keyColumn = "record_key";
            if (jsonColumn == null) jsonColumn = "json_data";
            if (processedColumn == null) processedColumn = "processed";
            if (fetchSize <= 0) fetchSize = 100;
        }

        public static DataSourceConfig defaults(String tableName) {
            return new DataSourceConfig(tableName, "record_key", "json_data", "processed", 100);
        }
    }
}
