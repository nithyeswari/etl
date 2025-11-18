package com.etl.service.kafka;

import com.etl.service.kafka.model.ExtractionMessage;
import com.etl.service.kafka.model.TransformationMessage;
import com.etl.service.JsonToCsvTransformer;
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

/**
 * Kafka consumer for extraction messages.
 * Transforms JSON to CSV format and publishes to next stage.
 * Only loaded when NOT in local profile (i.e., Kafka mode).
 */
@Service
@Slf4j
@RequiredArgsConstructor
@org.springframework.context.annotation.Profile("!local")
public class ExtractionConsumer {

    private final JsonToCsvTransformer transformer;
    private final KafkaTemplate<String, TransformationMessage> kafkaTemplate;
    private final KafkaTemplate<String, Object> deadLetterKafkaTemplate;

    @Value("${app.kafka.topics.data-transformation}")
    private String dataTransformationTopic;

    @Value("${app.kafka.topics.dead-letter}")
    private String deadLetterTopic;

    @KafkaListener(
            topics = "${app.kafka.topics.data-extraction}",
            groupId = "${spring.kafka.consumer.group-id}",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consume(
            @Payload ExtractionMessage message,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset,
            Acknowledgment acknowledgment
    ) {
        log.debug("Consumed extraction message: recordId={}, partition={}, offset={}",
                message.getRecordId(), partition, offset);

        try {
            // Transform JSON to CSV
            var csvFiles = transformer.transform(message.getRecordKey(), message.getJsonData());

            // Create transformation message
            TransformationMessage transformationMessage = TransformationMessage.builder()
                    .recordId(message.getRecordId())
                    .recordKey(message.getRecordKey())
                    .csvFiles(csvFiles)
                    .timestamp(System.currentTimeMillis())
                    .build();

            // Publish to next stage
            kafkaTemplate.send(dataTransformationTopic, message.getRecordKey(), transformationMessage)
                    .whenComplete((result, ex) -> {
                        if (ex != null) {
                            log.error("Failed to publish transformation message for record {}: {}",
                                    message.getRecordId(), ex.getMessage());
                            handleFailure(message, ex);
                        } else {
                            log.debug("Published transformation message for record {} to topic {}",
                                    message.getRecordId(), dataTransformationTopic);
                            // Acknowledge after successful processing
                            acknowledgment.acknowledge();
                        }
                    });

        } catch (Exception e) {
            log.error("Error transforming record {}: {}", message.getRecordId(), e.getMessage(), e);
            handleFailure(message, e);
            // Acknowledge to move forward (error is logged to dead letter queue)
            acknowledgment.acknowledge();
        }
    }

    private void handleFailure(ExtractionMessage message, Throwable error) {
        try {
            // Send to dead letter queue for manual investigation
            deadLetterKafkaTemplate.send(deadLetterTopic, message.getRecordKey(), message);
            log.warn("Sent failed message to dead letter queue: recordId={}", message.getRecordId());
        } catch (Exception e) {
            log.error("Failed to send message to dead letter queue: {}", e.getMessage(), e);
        }
    }
}
