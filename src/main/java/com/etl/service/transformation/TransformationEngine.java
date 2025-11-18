package com.etl.service.transformation;

import com.etl.config.EtlConfigLoader;
import com.etl.config.model.TableConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Transformation engine that applies configured transformations to data.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class TransformationEngine {

    private final EtlConfigLoader configLoader;

    /**
     * Apply transformation to a value based on configuration.
     */
    public Object transform(String value, TableConfig.FieldMapping fieldMapping) {
        if (value == null) {
            return fieldMapping.getDefaultValue();
        }

        String result = value;

        // Apply transformation if configured
        if (fieldMapping.getTransformation() != null) {
            result = applyTransformation(result, fieldMapping.getTransformation());
        }

        // Convert to appropriate data type
        return convertToDataType(result, fieldMapping.getDataType());
    }

    private String applyTransformation(String value, String transformationName) {
        return switch (transformationName.toLowerCase()) {
            case "uppercase" -> value.toUpperCase();
            case "lowercase" -> value.toLowerCase();
            case "trim" -> value.trim();
            case "capitalize" -> capitalize(value);
            case "remove_spaces" -> value.replaceAll("\\s+", "");
            case "phone_format" -> formatPhone(value);
            default -> {
                log.warn("Unknown transformation: {}", transformationName);
                yield value;
            }
        };
    }

    private Object convertToDataType(String value, String dataType) {
        if (value == null || dataType == null) {
            return value;
        }

        try {
            String type = dataType.toUpperCase();

            if (type.startsWith("VARCHAR") || type.equals("TEXT") || type.equals("STRING")) {
                return value;
            } else if (type.equals("INTEGER") || type.equals("INT")) {
                return Integer.parseInt(value);
            } else if (type.equals("BIGINT") || type.equals("LONG")) {
                return Long.parseLong(value);
            } else if (type.startsWith("DECIMAL") || type.equals("NUMERIC") || type.equals("DOUBLE")) {
                return Double.parseDouble(value);
            } else if (type.equals("BOOLEAN") || type.equals("BOOL")) {
                return Boolean.parseBoolean(value);
            } else if (type.equals("DATE") || type.equals("TIMESTAMP")) {
                return value; // Keep as string, DuckDB will parse
            }

            return value;
        } catch (Exception e) {
            log.warn("Failed to convert value '{}' to type {}: {}", value, dataType, e.getMessage());
            return value;
        }
    }

    private String capitalize(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        return value.substring(0, 1).toUpperCase() + value.substring(1).toLowerCase();
    }

    private String formatPhone(String value) {
        if (value == null) {
            return null;
        }

        // Remove all non-digit characters
        String digits = value.replaceAll("[^0-9]", "");

        // Format as +1-XXX-XXX-XXXX for US numbers
        if (digits.length() == 10) {
            return String.format("+1-%s-%s-%s",
                digits.substring(0, 3),
                digits.substring(3, 6),
                digits.substring(6));
        } else if (digits.length() == 11 && digits.startsWith("1")) {
            return String.format("+1-%s-%s-%s",
                digits.substring(1, 4),
                digits.substring(4, 7),
                digits.substring(7));
        }

        return value;
    }

    /**
     * Validate value against field mapping rules.
     */
    public boolean validate(String value, TableConfig.FieldMapping fieldMapping) {
        if (fieldMapping.getValidations() == null || fieldMapping.getValidations().isEmpty()) {
            return true;
        }

        for (TableConfig.ValidationRule rule : fieldMapping.getValidations()) {
            if (!validateRule(value, rule)) {
                log.warn("Validation failed for value '{}': {}", value, rule.getMessage());
                return false;
            }
        }

        return true;
    }

    private boolean validateRule(String value, TableConfig.ValidationRule rule) {
        if (value == null) {
            return false;
        }

        return switch (rule.getType().toLowerCase()) {
            case "regex" -> value.matches(rule.getPattern());
            case "length" -> {
                String[] parts = rule.getPattern().split(",");
                int length = value.length();
                int min = Integer.parseInt(parts[0]);
                int max = parts.length > 1 ? Integer.parseInt(parts[1]) : Integer.MAX_VALUE;
                yield length >= min && length <= max;
            }
            case "range" -> {
                String[] parts = rule.getPattern().split(",");
                double val = Double.parseDouble(value);
                double min = Double.parseDouble(parts[0]);
                double max = Double.parseDouble(parts[1]);
                yield val >= min && val <= max;
            }
            default -> {
                log.warn("Unknown validation type: {}", rule.getType());
                yield true;
            }
        };
    }
}
