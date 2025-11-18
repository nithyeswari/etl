package com.etl.service.kafka;

import com.etl.service.kafka.model.FileWritingMessage;
import com.etl.service.kafka.model.TransformationMessage;
import com.etl.service.CsvFileWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Kafka consumer for transformation messages.
 * Writes CSV files to disk and publishes completion message.
 * Only loaded when NOT in local profile (i.e., Kafka mode).
 */
@Service
@Slf4j
@RequiredArgsConstructor
@org.springframework.context.annotation.Profile("!local")
public class TransformationConsumer {

    private final CsvFileWriter csvFileWriter;
    private final KafkaTemplate<String, FileWritingMessage> kafkaTemplate;
    private final KafkaTemplate<String, Object> deadLetterKafkaTemplate;

    @Value("${app.kafka.topics.file-writing}")
    private String fileWritingTopic;

    @Value("${app.kafka.topics.dead-letter}")
    private String deadLetterTopic;

    @KafkaListener(
            topics = "${app.kafka.topics.data-transformation}",
            groupId = "${spring.kafka.consumer.group-id}",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consume(
            @Payload TransformationMessage message,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset,
            Acknowledgment acknowledgment
    ) {
        log.debug("Consumed transformation message: recordId={}, partition={}, offset={}",
                message.getRecordId(), partition, offset);

        try {
            // Write CSV files
            List<String> writtenFiles = csvFileWriter.writeFiles(message.getRecordKey(), message.getCsvFiles());

            // Generate DuckDB script
            csvFileWriter.generateDuckDBScript(message.getRecordKey());

            // Create file writing message
            FileWritingMessage fileWritingMessage = FileWritingMessage.builder()
                    .recordId(message.getRecordId())
                    .recordKey(message.getRecordKey())
                    .filesWritten(writtenFiles.toArray(new String[0]))
                    .success(true)
                    .timestamp(System.currentTimeMillis())
                    .build();

            // Publish completion message
            kafkaTemplate.send(fileWritingTopic, message.getRecordKey(), fileWritingMessage)
                    .whenComplete((result, ex) -> {
                        if (ex != null) {
                            log.error("Failed to publish file writing message for record {}: {}",
                                    message.getRecordId(), ex.getMessage());
                        } else {
                            log.info("Successfully wrote {} files for record {}",
                                    writtenFiles.size(), message.getRecordId());
                        }
                    });

            // Acknowledge successful processing
            acknowledgment.acknowledge();

        } catch (Exception e) {
            log.error("Error writing files for record {}: {}", message.getRecordId(), e.getMessage(), e);
            handleFailure(message, e);
            // Acknowledge to move forward
            acknowledgment.acknowledge();
        }
    }

    private void handleFailure(TransformationMessage message, Throwable error) {
        try {
            // Send to dead letter queue
            deadLetterKafkaTemplate.send(deadLetterTopic, message.getRecordKey(), message);

            // Also publish failure message
            FileWritingMessage failureMessage = FileWritingMessage.builder()
                    .recordId(message.getRecordId())
                    .recordKey(message.getRecordKey())
                    .success(false)
                    .errorMessage(error.getMessage())
                    .timestamp(System.currentTimeMillis())
                    .build();

            kafkaTemplate.send(fileWritingTopic, message.getRecordKey(), failureMessage);

            log.warn("Sent failed message to dead letter queue: recordId={}", message.getRecordId());
        } catch (Exception e) {
            log.error("Failed to handle failure for record {}: {}", message.getRecordId(), e.getMessage(), e);
        }
    }
}
