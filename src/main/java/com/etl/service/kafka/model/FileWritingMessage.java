package com.etl.service.kafka.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Kafka message for file writing events.
 * Sent when CSV files have been written to disk.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileWritingMessage implements Serializable {

    private Long recordId;
    private String recordKey;
    private String[] filesWritten;
    private boolean success;
    private String errorMessage;
}
