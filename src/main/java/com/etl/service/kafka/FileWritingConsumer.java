package com.etl.service.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;

/**
 * Kafka consumer for file writing completion messages.
 * Updates database records to mark them as processed.
 * Updated to use JDBC instead of JPA for better performance.
 * Only loaded when NOT in local profile (i.e., Kafka mode).
 */
@Service
@Slf4j
@RequiredArgsConstructor
@org.springframework.context.annotation.Profile("!local")
public class FileWritingConsumer {

    private final JdbcTemplate jdbcTemplate;

    @KafkaListener(
            topics = "${app.kafka.topics.file-writing}",
            groupId = "${spring.kafka.consumer.group-id}",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consume(
            @Payload FileWritingMessage message,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset,
            Acknowledgment acknowledgment
    ) {
        log.debug("Consumed file writing message: recordId={}, success={}, partition={}, offset={}",
                message.getRecordId(), message.isSuccess(), partition, offset);

        try {
            if (message.isSuccess()) {
                // Mark record as processed using JDBC
                String sql = """
                    UPDATE data_records
                    SET processed = true, processed_at = ?
                    WHERE id = ?
                    """;

                int updated = jdbcTemplate.update(sql,
                    Timestamp.from(Instant.now()),
                    message.getRecordId()
                );

                if (updated == 0) {
                    log.warn("Record not found: {}", message.getRecordId());
                } else {
                    log.info("Marked record {} as processed. Files written: {}",
                            message.getRecordId(),
                            message.getFilesWritten() != null ? Arrays.toString(message.getFilesWritten()) : "none");
                }
            } else {
                log.error("File writing failed for record {}: {}",
                        message.getRecordId(), message.getErrorMessage());
            }

            acknowledgment.acknowledge();

        } catch (Exception e) {
            log.error("Error updating record {}: {}", message.getRecordId(), e.getMessage(), e);
            // Acknowledge anyway to prevent infinite retries
            acknowledgment.acknowledge();
        }
    }
}
