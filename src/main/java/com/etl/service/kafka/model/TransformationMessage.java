package com.etl.service.kafka.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.Map;

/**
 * Kafka message for transformation events.
 * Sent when JSON data has been transformed to CSV format.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransformationMessage implements Serializable {

    private Long recordId;
    private String recordKey;
    private String tableName;
    private Map<String, String> csvData;  // tableName -> CSV content
    private boolean success;
    private String errorMessage;
}
