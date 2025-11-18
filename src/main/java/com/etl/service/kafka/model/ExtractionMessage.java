package com.etl.service.kafka.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Kafka message for data extraction events.
 * Sent when records are extracted from the database.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExtractionMessage implements Serializable {

    private Long recordId;
    private String recordKey;
    private String jsonData;
    private String tableName;
}
