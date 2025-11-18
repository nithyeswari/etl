package com.etl.config.model;

import lombok.Data;

import java.util.Map;

/**
 * Data dictionary for standardizing data types and formats.
 */
@Data
public class DataDictionary {
    /**
     * Standard data type mappings
     */
    private Map<String, DataType> dataTypes;

    /**
     * Standard transformations
     */
    private Map<String, Transformation> transformations;

    /**
     * Business glossary
     */
    private Map<String, BusinessTerm> businessTerms;

    @Data
    public static class DataType {
        /**
         * Type name (e.g., "email", "phone", "currency")
         */
        private String name;

        /**
         * DuckDB data type
         */
        private String duckdbType;

        /**
         * Format/pattern
         */
        private String format;

        /**
         * Validation regex
         */
        private String validationPattern;

        /**
         * Description
         */
        private String description;

        /**
         * Example values
         */
        private String[] examples;
    }

    @Data
    public static class Transformation {
        /**
         * Transformation name
         */
        private String name;

        /**
         * Implementation class
         */
        private String implementationClass;

        /**
         * Description
         */
        private String description;

        /**
         * Parameters
         */
        private Map<String, String> parameters;
    }

    @Data
    public static class BusinessTerm {
        /**
         * Term name
         */
        private String name;

        /**
         * Definition
         */
        private String definition;

        /**
         * Synonyms
         */
        private String[] synonyms;

        /**
         * Related terms
         */
        private String[] relatedTerms;

        /**
         * Standard field mapping
         */
        private String standardFieldName;
    }
}
