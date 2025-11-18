package com.etl.service;

import com.etl.service.kafka.model.TransformationMessage;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.*;

/**
 * Service for writing CSV files with DuckDB optimization.
 * Uses streaming and buffering for efficient file I/O.
 */
@Service
@Slf4j
public class CsvFileWriter {

    @Value("${app.etl.output-directory}")
    private String outputDirectory;

    @Value("${app.etl.file-buffer-size}")
    private int bufferSize;

    /**
     * Write CSV files to disk with DuckDB-friendly format.
     * CSV format: UTF-8, comma-delimited, quoted strings, headers included.
     *
     * @param recordKey unique identifier for grouping files
     * @param csvFiles map of filename to CSV data
     * @return list of written file paths
     */
    public List<String> writeFiles(String recordKey, Map<String, TransformationMessage.CsvFileData> csvFiles) {
        List<String> writtenFiles = new ArrayList<>();

        try {
            // Create output directory structure
            Path recordDir = createRecordDirectory(recordKey);

            // Write each CSV file
            for (Map.Entry<String, TransformationMessage.CsvFileData> entry : csvFiles.entrySet()) {
                String fileName = entry.getKey();
                TransformationMessage.CsvFileData csvData = entry.getValue();

                Path filePath = recordDir.resolve(fileName);
                writeCSVFile(filePath, csvData);
                writtenFiles.add(filePath.toString());

                log.debug("Written file: {} with {} rows", filePath, csvData.getRows().length);
            }

            // Generate metadata file for relationships
            generateMetadata(recordDir, csvFiles);

            return writtenFiles;
        } catch (IOException e) {
            log.error("Error writing CSV files for record {}: {}", recordKey, e.getMessage(), e);
            throw new RuntimeException("Failed to write CSV files", e);
        }
    }

    /**
     * Create directory for record's CSV files.
     */
    private Path createRecordDirectory(String recordKey) throws IOException {
        // Sanitize record key for filesystem
        String sanitizedKey = recordKey.replaceAll("[^a-zA-Z0-9-_]", "_");
        Path recordDir = Paths.get(outputDirectory, sanitizedKey);

        if (!Files.exists(recordDir)) {
            Files.createDirectories(recordDir);
        }

        return recordDir;
    }

    /**
     * Write CSV file with DuckDB-compatible format.
     */
    private void writeCSVFile(Path filePath, TransformationMessage.CsvFileData csvData) throws IOException {
        // DuckDB-friendly CSV format
        CSVFormat csvFormat = CSVFormat.DEFAULT.builder()
                .setHeader(csvData.getHeaders())
                .setDelimiter(',')
                .setQuoteMode(org.apache.commons.csv.QuoteMode.MINIMAL)
                .setRecordSeparator("\n")
                .setNullString("")
                .setTrim(true)
                .build();

        // Use buffered writer for better performance
        try (BufferedWriter writer = Files.newBufferedWriter(
                filePath,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING
        );
             CSVPrinter printer = new CSVPrinter(writer, csvFormat)) {

            // Write data rows
            for (String[] row : csvData.getRows()) {
                printer.printRecord((Object[]) row);
            }

            printer.flush();
        }
    }

    /**
     * Append data to existing CSV file (for streaming scenarios).
     */
    public void appendToCSVFile(Path filePath, TransformationMessage.CsvFileData csvData, boolean writeHeader) throws IOException {
        CSVFormat csvFormat = CSVFormat.DEFAULT.builder()
                .setDelimiter(',')
                .setQuoteMode(org.apache.commons.csv.QuoteMode.MINIMAL)
                .setRecordSeparator("\n")
                .setNullString("")
                .setTrim(true)
                .build();

        boolean fileExists = Files.exists(filePath);

        try (BufferedWriter writer = Files.newBufferedWriter(
                filePath,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND
        );
             CSVPrinter printer = new CSVPrinter(writer, csvFormat)) {

            // Write header only if file is new or explicitly requested
            if (!fileExists || writeHeader) {
                printer.printRecord((Object[]) csvData.getHeaders());
            }

            // Write data rows
            for (String[] row : csvData.getRows()) {
                printer.printRecord((Object[]) row);
            }

            printer.flush();
        }
    }

    /**
     * Generate metadata file describing table relationships.
     * This helps DuckDB understand foreign key relationships.
     */
    private void generateMetadata(Path recordDir, Map<String, TransformationMessage.CsvFileData> csvFiles) throws IOException {
        Path metadataFile = recordDir.resolve("_metadata.json");

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("generated_at", System.currentTimeMillis());
        metadata.put("tables", new ArrayList<>());

        List<Map<String, Object>> tables = (List<Map<String, Object>>) metadata.get("tables");

        for (Map.Entry<String, TransformationMessage.CsvFileData> entry : csvFiles.entrySet()) {
            String fileName = entry.getKey();
            TransformationMessage.CsvFileData csvData = entry.getValue();

            Map<String, Object> tableInfo = new LinkedHashMap<>();
            tableInfo.put("file", fileName);
            tableInfo.put("table_name", fileName.replace(".csv", ""));
            tableInfo.put("columns", csvData.getHeaders());
            tableInfo.put("row_count", csvData.getRows().length);
            tableInfo.put("parent_key", csvData.getParentKey());

            tables.add(tableInfo);
        }

        // Write metadata as JSON
        String metadataJson = new com.fasterxml.jackson.databind.ObjectMapper()
                .writerWithDefaultPrettyPrinter()
                .writeValueAsString(metadata);

        Files.writeString(metadataFile, metadataJson, StandardCharsets.UTF_8);
    }

    /**
     * Generate DuckDB import script for easy data loading.
     */
    public void generateDuckDBScript(String recordKey) throws IOException {
        String sanitizedKey = recordKey.replaceAll("[^a-zA-Z0-9-_]", "_");
        Path recordDir = Paths.get(outputDirectory, sanitizedKey);
        Path scriptFile = recordDir.resolve("load_duckdb.sql");

        StringBuilder script = new StringBuilder();
        script.append("-- DuckDB import script for record: ").append(recordKey).append("\n\n");

        // Find all CSV files in directory
        Files.list(recordDir)
                .filter(path -> path.toString().endsWith(".csv"))
                .forEach(csvFile -> {
                    String tableName = csvFile.getFileName().toString().replace(".csv", "");
                    script.append("CREATE TABLE ").append(tableName).append(" AS\n");
                    script.append("SELECT * FROM read_csv_auto('").append(csvFile.getFileName()).append("');\n\n");
                });

        Files.writeString(scriptFile, script.toString(), StandardCharsets.UTF_8);
        log.info("Generated DuckDB import script: {}", scriptFile);
    }
}
