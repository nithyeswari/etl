package com.etl.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Kafka topic configuration.
 * Creates topics with appropriate partitions and replication for scalability.
 * Only loaded when NOT in local profile (i.e., production/Kafka mode).
 */
@Configuration
@org.springframework.context.annotation.Profile("!local")
public class KafkaTopicConfig {

    @Value("${app.kafka.topics.data-extraction}")
    private String dataExtractionTopic;

    @Value("${app.kafka.topics.data-transformation}")
    private String dataTransformationTopic;

    @Value("${app.kafka.topics.file-writing}")
    private String fileWritingTopic;

    @Value("${app.kafka.topics.dead-letter}")
    private String deadLetterTopic;

    @Value("${app.kafka.partitions}")
    private int partitions;

    @Value("${app.kafka.replication-factor}")
    private int replicationFactor;

    @Bean
    public NewTopic dataExtractionTopic() {
        return TopicBuilder.name(dataExtractionTopic)
                .partitions(partitions)
                .replicas(replicationFactor)
                .build();
    }

    @Bean
    public NewTopic dataTransformationTopic() {
        return TopicBuilder.name(dataTransformationTopic)
                .partitions(partitions)
                .replicas(replicationFactor)
                .build();
    }

    @Bean
    public NewTopic fileWritingTopic() {
        return TopicBuilder.name(fileWritingTopic)
                .partitions(partitions)
                .replicas(replicationFactor)
                .build();
    }

    @Bean
    public NewTopic deadLetterTopic() {
        return TopicBuilder.name(deadLetterTopic)
                .partitions(partitions)
                .replicas(replicationFactor)
                .build();
    }
}
