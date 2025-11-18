package com.etl.integration;

import com.etl.domain.entity.DataRecord;
import com.etl.domain.repository.DataRecordRepository;
import com.etl.service.DataExtractionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Integration test for the complete ETL pipeline.
 */
@SpringBootTest
@ActiveProfiles("test")
@EmbeddedKafka(
        partitions = 1,
        topics = {
                "data-extraction-topic",
                "data-transformation-topic",
                "file-writing-topic",
                "dead-letter-topic"
        },
        brokerProperties = {
                "listeners=PLAINTEXT://localhost:9092",
                "port=9092"
        }
)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class EtlIntegrationTest {

    @Autowired
    private DataRecordRepository dataRecordRepository;

    @Autowired
    private DataExtractionService dataExtractionService;

    @BeforeEach
    void setUp() {
        dataRecordRepository.deleteAll();
    }

    @Test
    void shouldProcessCompleteEtlPipeline() {
        // Given: Insert test record with complex JSON
        String jsonData = """
                {
                    "customerId": "CUST-001",
                    "customerName": "ACME Corporation",
                    "contactEmail": "contact@acme.com",
                    "orders": [
                        {
                            "orderId": "ORD-001",
                            "orderDate": "2024-01-15",
                            "totalAmount": 1500.00,
                            "items": [
                                {
                                    "productId": "PROD-101",
                                    "productName": "Widget A",
                                    "quantity": 10,
                                    "unitPrice": 50.00
                                },
                                {
                                    "productId": "PROD-102",
                                    "productName": "Widget B",
                                    "quantity": 20,
                                    "unitPrice": 50.00
                                }
                            ]
                        },
                        {
                            "orderId": "ORD-002",
                            "orderDate": "2024-01-20",
                            "totalAmount": 3000.00,
                            "items": [
                                {
                                    "productId": "PROD-103",
                                    "productName": "Widget C",
                                    "quantity": 30,
                                    "unitPrice": 100.00
                                }
                            ]
                        }
                    ],
                    "address": {
                        "street": "123 Business Ave",
                        "city": "New York",
                        "state": "NY",
                        "zipCode": "10001",
                        "country": "USA"
                    }
                }
                """;

        DataRecord record = DataRecord.builder()
                .recordKey("TEST-REC-001")
                .jsonData(jsonData)
                .processed(false)
                .createdAt(LocalDateTime.now())
                .build();

        dataRecordRepository.save(record);

        // When: Trigger extraction
        dataExtractionService.triggerExtraction();

        // Then: Wait for processing to complete and verify record is marked as processed
        await()
                .atMost(30, TimeUnit.SECONDS)
                .pollInterval(1, TimeUnit.SECONDS)
                .untilAsserted(() -> {
                    DataRecord processedRecord = dataRecordRepository.findById(record.getId()).orElseThrow();
                    assertThat(processedRecord.getProcessed()).isTrue();
                    assertThat(processedRecord.getProcessedAt()).isNotNull();
                });
    }

    @Test
    void shouldHandleMultipleRecordsConcurrently() {
        // Given: Insert multiple test records
        for (int i = 1; i <= 5; i++) {
            String jsonData = String.format("""
                    {
                        "id": %d,
                        "name": "Record %d",
                        "value": %d
                    }
                    """, i, i, i * 100);

            DataRecord record = DataRecord.builder()
                    .recordKey("TEST-REC-" + String.format("%03d", i))
                    .jsonData(jsonData)
                    .processed(false)
                    .createdAt(LocalDateTime.now())
                    .build();

            dataRecordRepository.save(record);
        }

        // When: Trigger extraction
        dataExtractionService.triggerExtraction();

        // Then: Wait for all records to be processed
        await()
                .atMost(30, TimeUnit.SECONDS)
                .pollInterval(1, TimeUnit.SECONDS)
                .untilAsserted(() -> {
                    long processedCount = dataRecordRepository.findAll().stream()
                            .filter(DataRecord::getProcessed)
                            .count();
                    assertThat(processedCount).isEqualTo(5);
                });
    }

    @Test
    void shouldHandleEmptyJsonObject() {
        // Given: Insert record with minimal JSON
        String jsonData = "{}";

        DataRecord record = DataRecord.builder()
                .recordKey("TEST-REC-EMPTY")
                .jsonData(jsonData)
                .processed(false)
                .createdAt(LocalDateTime.now())
                .build();

        dataRecordRepository.save(record);

        // When: Trigger extraction
        dataExtractionService.triggerExtraction();

        // Then: Record should still be processed successfully
        await()
                .atMost(30, TimeUnit.SECONDS)
                .pollInterval(1, TimeUnit.SECONDS)
                .untilAsserted(() -> {
                    DataRecord processedRecord = dataRecordRepository.findById(record.getId()).orElseThrow();
                    assertThat(processedRecord.getProcessed()).isTrue();
                });
    }
}
