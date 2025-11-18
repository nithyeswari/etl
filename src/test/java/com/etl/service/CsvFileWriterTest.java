package com.etl.service;

import com.etl.domain.model.TransformationMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for CsvFileWriter.
 */
class CsvFileWriterTest {

    private CsvFileWriter csvFileWriter;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        csvFileWriter = new CsvFileWriter();
        ReflectionTestUtils.setField(csvFileWriter, "outputDirectory", tempDir.toString());
        ReflectionTestUtils.setField(csvFileWriter, "bufferSize", 8192);
    }

    @Test
    void shouldWriteCsvFiles() throws IOException {
        // Given
        Map<String, TransformationMessage.CsvFileData> csvFiles = new HashMap<>();

        TransformationMessage.CsvFileData mainCsv = TransformationMessage.CsvFileData.builder()
                .fileName("main.csv")
                .headers(new String[]{"id", "name", "age"})
                .rows(new String[][]{
                        {"1", "John Doe", "30"},
                        {"2", "Jane Smith", "25"}
                })
                .build();

        csvFiles.put("main.csv", mainCsv);

        // When
        List<String> writtenFiles = csvFileWriter.writeFiles("test-record", csvFiles);

        // Then
        assertThat(writtenFiles).hasSize(1);

        Path csvFile = Path.of(writtenFiles.get(0));
        assertThat(csvFile).exists();

        List<String> lines = Files.readAllLines(csvFile);
        assertThat(lines).hasSize(3); // Header + 2 data rows
        assertThat(lines.get(0)).contains("id", "name", "age");
        assertThat(lines.get(1)).contains("1", "John Doe", "30");
        assertThat(lines.get(2)).contains("2", "Jane Smith", "25");
    }

    @Test
    void shouldCreateMetadataFile() throws IOException {
        // Given
        Map<String, TransformationMessage.CsvFileData> csvFiles = new HashMap<>();

        TransformationMessage.CsvFileData mainCsv = TransformationMessage.CsvFileData.builder()
                .fileName("main.csv")
                .headers(new String[]{"id", "name"})
                .rows(new String[][]{{"1", "John"}})
                .parentKey(null)
                .build();

        TransformationMessage.CsvFileData childCsv = TransformationMessage.CsvFileData.builder()
                .fileName("main_address.csv")
                .headers(new String[]{"parent_id", "id", "street"})
                .rows(new String[][]{{"1", "addr-1", "123 Main St"}})
                .parentKey("1")
                .build();

        csvFiles.put("main.csv", mainCsv);
        csvFiles.put("main_address.csv", childCsv);

        // When
        csvFileWriter.writeFiles("test-record-2", csvFiles);

        // Then
        Path metadataFile = tempDir.resolve("test-record-2").resolve("_metadata.json");
        assertThat(metadataFile).exists();

        String metadata = Files.readString(metadataFile);
        assertThat(metadata).contains("main.csv", "main_address.csv");
        assertThat(metadata).contains("parent_key");
    }

    @Test
    void shouldGenerateDuckDBScript() throws IOException {
        // Given
        Map<String, TransformationMessage.CsvFileData> csvFiles = new HashMap<>();

        TransformationMessage.CsvFileData mainCsv = TransformationMessage.CsvFileData.builder()
                .fileName("customers.csv")
                .headers(new String[]{"id", "name"})
                .rows(new String[][]{{"1", "ACME"}})
                .build();

        csvFiles.put("customers.csv", mainCsv);
        csvFileWriter.writeFiles("test-record-3", csvFiles);

        // When
        csvFileWriter.generateDuckDBScript("test-record-3");

        // Then
        Path scriptFile = tempDir.resolve("test-record-3").resolve("load_duckdb.sql");
        assertThat(scriptFile).exists();

        String script = Files.readString(scriptFile);
        assertThat(script).contains("CREATE TABLE customers");
        assertThat(script).contains("read_csv_auto");
        assertThat(script).contains("customers.csv");
    }

    @Test
    void shouldHandleSpecialCharactersInRecordKey() {
        // Given
        String recordKey = "record/with:special*chars?";
        Map<String, TransformationMessage.CsvFileData> csvFiles = new HashMap<>();

        TransformationMessage.CsvFileData csv = TransformationMessage.CsvFileData.builder()
                .fileName("test.csv")
                .headers(new String[]{"id"})
                .rows(new String[][]{{"1"}})
                .build();

        csvFiles.put("test.csv", csv);

        // When
        List<String> writtenFiles = csvFileWriter.writeFiles(recordKey, csvFiles);

        // Then
        assertThat(writtenFiles).isNotEmpty();
        // Record key should be sanitized
        assertThat(writtenFiles.get(0)).contains("record_with_special_chars_");
    }
}
