package com.etl.config.model;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * Configuration for a table/entity to be processed.
 */
@Data
public class TableConfig {
    /**
     * Source table/entity name in the database
     */
    private String sourceTable;

    /**
     * Column containing the JSON data
     */
    private String jsonColumn;

    /**
     * Query to fetch unprocessed records
     */
    private String query;

    /**
     * Primary key column
     */
    private String keyColumn;

    /**
     * Batch size for processing
     */
    private Integer batchSize;

    /**
     * Field mappings and transformations
     */
    private Map<String, FieldMapping> fieldMappings;

    /**
     * Array/list field configurations
     */
    private Map<String, ArrayFieldConfig> arrayFields;

    /**
     * Nested object configurations
     */
    private Map<String, NestedObjectConfig> nestedObjects;

    /**
     * DuckDB specific configuration
     */
    private DuckDBConfig duckdb;

    @Data
    public static class FieldMapping {
        /**
         * Source field path in JSON (supports dot notation: "address.city")
         */
        private String sourcePath;

        /**
         * Target column name in CSV
         */
        private String targetColumn;

        /**
         * Data type for DuckDB
         */
        private String dataType;

        /**
         * Transformation to apply (e.g., "uppercase", "lowercase", "trim", "custom")
         */
        private String transformation;

        /**
         * Custom transformation class (if transformation = "custom")
         */
        private String transformationClass;

        /**
         * Default value if source is null
         */
        private String defaultValue;

        /**
         * Validation rules
         */
        private List<ValidationRule> validations;
    }

    @Data
    public static class ValidationRule {
        private String type; // "regex", "range", "length", "custom"
        private String pattern;
        private String message;
    }

    @Data
    public static class ArrayFieldConfig {
        /**
         * JSON path to array
         */
        private String sourcePath;

        /**
         * Target table name for array items
         */
        private String targetTable;

        /**
         * Whether to include array index
         */
        private Boolean includeIndex;

        /**
         * Field mappings for array items
         */
        private Map<String, FieldMapping> itemMappings;
    }

    @Data
    public static class NestedObjectConfig {
        /**
         * JSON path to nested object
         */
        private String sourcePath;

        /**
         * Target table name
         */
        private String targetTable;

        /**
         * Field mappings for nested object
         */
        private Map<String, FieldMapping> fieldMappings;

        /**
         * Further nested objects within this object
         */
        private Map<String, NestedObjectConfig> nestedObjects;
    }

    @Data
    public static class DuckDBConfig {
        /**
         * Primary key for DuckDB table
         */
        private String primaryKey;

        /**
         * Foreign key relationships
         */
        private List<ForeignKey> foreignKeys;

        /**
         * Indexes to create
         */
        private List<String> indexes;

        /**
         * Partitioning strategy
         */
        private PartitionConfig partition;

        /**
         * Custom DuckDB table properties
         */
        private Map<String, String> tableProperties;
    }

    @Data
    public static class ForeignKey {
        private String column;
        private String referencedTable;
        private String referencedColumn;
    }

    @Data
    public static class PartitionConfig {
        private String type; // "range", "hash", "list"
        private String column;
        private Integer partitions;
    }
}
