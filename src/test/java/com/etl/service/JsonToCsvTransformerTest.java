package com.etl.service;

import com.etl.domain.model.TransformationMessage;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for JsonToCsvTransformer.
 */
class JsonToCsvTransformerTest {

    private JsonToCsvTransformer transformer;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        transformer = new JsonToCsvTransformer(objectMapper);
    }

    @Test
    void shouldTransformSimpleJson() {
        // Given
        String json = """
                {
                    "id": 1,
                    "name": "John Doe",
                    "age": 30,
                    "email": "john@example.com"
                }
                """;

        // When
        Map<String, TransformationMessage.CsvFileData> result = transformer.transform("rec-001", json);

        // Then
        assertThat(result).isNotEmpty();
        assertThat(result).containsKey("main.csv");

        TransformationMessage.CsvFileData mainCsv = result.get("main.csv");
        assertThat(mainCsv.getHeaders()).contains("id", "name", "age", "email");
        assertThat(mainCsv.getRows().length).isEqualTo(1);
        assertThat(mainCsv.getRows()[0]).contains("rec-001", "John Doe", "30", "john@example.com");
    }

    @Test
    void shouldTransformJsonWithNestedObject() {
        // Given
        String json = """
                {
                    "id": 1,
                    "name": "John Doe",
                    "address": {
                        "street": "123 Main St",
                        "city": "New York",
                        "zipCode": "10001"
                    }
                }
                """;

        // When
        Map<String, TransformationMessage.CsvFileData> result = transformer.transform("rec-002", json);

        // Then
        assertThat(result).hasSize(2);
        assertThat(result).containsKeys("main.csv", "main_address.csv");

        // Verify main table
        TransformationMessage.CsvFileData mainCsv = result.get("main.csv");
        assertThat(mainCsv.getHeaders()).contains("id", "name");

        // Verify nested address table
        TransformationMessage.CsvFileData addressCsv = result.get("main_address.csv");
        assertThat(addressCsv.getHeaders()).contains("parent_id", "id", "street", "city", "zipCode");
        assertThat(addressCsv.getParentKey()).isEqualTo("rec-002");
    }

    @Test
    void shouldTransformJsonWithArray() {
        // Given
        String json = """
                {
                    "id": 1,
                    "name": "John Doe",
                    "phoneNumbers": [
                        "555-1234",
                        "555-5678"
                    ]
                }
                """;

        // When
        Map<String, TransformationMessage.CsvFileData> result = transformer.transform("rec-003", json);

        // Then
        assertThat(result).hasSize(2);
        assertThat(result).containsKeys("main.csv", "main_phoneNumbers.csv");

        // Verify phone numbers array table
        TransformationMessage.CsvFileData phonesCsv = result.get("main_phoneNumbers.csv");
        assertThat(phonesCsv.getHeaders()).contains("parent_id", "array_index", "value");
        assertThat(phonesCsv.getRows().length).isEqualTo(2);
        assertThat(phonesCsv.getRows()[0]).contains("rec-003", "0", "555-1234");
        assertThat(phonesCsv.getRows()[1]).contains("rec-003", "1", "555-5678");
    }

    @Test
    void shouldTransformJsonWithComplexNestedStructure() {
        // Given
        String json = """
                {
                    "id": 1,
                    "customer": "ACME Corp",
                    "orders": [
                        {
                            "orderId": "ORD-001",
                            "amount": 1500.00,
                            "items": [
                                {"productId": "P1", "quantity": 2},
                                {"productId": "P2", "quantity": 5}
                            ]
                        },
                        {
                            "orderId": "ORD-002",
                            "amount": 2300.00,
                            "items": [
                                {"productId": "P3", "quantity": 1}
                            ]
                        }
                    ]
                }
                """;

        // When
        Map<String, TransformationMessage.CsvFileData> result = transformer.transform("rec-004", json);

        // Then
        assertThat(result).hasSize(3);
        assertThat(result).containsKeys("main.csv", "main_orders.csv", "main_orders_items.csv");

        // Verify main table
        TransformationMessage.CsvFileData mainCsv = result.get("main.csv");
        assertThat(mainCsv.getHeaders()).contains("id", "customer");

        // Verify orders table
        TransformationMessage.CsvFileData ordersCsv = result.get("main_orders.csv");
        assertThat(ordersCsv.getRows().length).isEqualTo(2);
        assertThat(ordersCsv.getHeaders()).contains("parent_id", "array_index", "id", "orderId", "amount");

        // Verify items table
        TransformationMessage.CsvFileData itemsCsv = result.get("main_orders_items.csv");
        assertThat(itemsCsv.getRows().length).isEqualTo(3); // Total items across all orders
    }

    @Test
    void shouldHandleNullValues() {
        // Given
        String json = """
                {
                    "id": 1,
                    "name": "John Doe",
                    "middleName": null,
                    "age": 30
                }
                """;

        // When
        Map<String, TransformationMessage.CsvFileData> result = transformer.transform("rec-005", json);

        // Then
        TransformationMessage.CsvFileData mainCsv = result.get("main.csv");
        assertThat(mainCsv.getHeaders()).contains("middleName");
        // Find the middleName column index
        int middleNameIndex = -1;
        for (int i = 0; i < mainCsv.getHeaders().length; i++) {
            if ("middleName".equals(mainCsv.getHeaders()[i])) {
                middleNameIndex = i;
                break;
            }
        }
        assertThat(mainCsv.getRows()[0][middleNameIndex]).isEmpty();
    }
}
