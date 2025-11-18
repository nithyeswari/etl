package com.etl.infrastructure.writer;

import com.etl.core.contract.DataWriter;
import com.etl.core.model.TransformedData;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * CSV writer implementation using Apache Commons CSV.
 * Thread-safe and supports buffered writing for performance.
 */
public class CsvDataWriter implements DataWriter {

    private final Path outputDirectory;
    private final CSVFormat csvFormat;
    private final boolean includeHeaders;

    public CsvDataWriter(Path outputDirectory, CSVFormat csvFormat, boolean includeHeaders) {
        this.outputDirectory = outputDirectory;
        this.csvFormat = csvFormat;
        this.includeHeaders = includeHeaders;
    }

    public CsvDataWriter(Path outputDirectory) {
        this(outputDirectory, CSVFormat.DEFAULT, true);
    }

    @Override
    public WriteResult write(TransformedData data) throws WriterException {
        Instant start = Instant.now();

        try {
            // Ensure output directory exists
            Files.createDirectories(outputDirectory);

            // Generate output file path
            Path outputPath = outputDirectory.resolve(data.tableName() + ".csv");

            long rowsWritten = 0;
            long bytesWritten = 0;

            // Write main data
            if (data.hasRows()) {
                bytesWritten += writeRows(outputPath, data.rows());
                rowsWritten = data.rows().size();
            }

            // Write nested data to separate files
            if (data.hasNestedData()) {
                for (var entry : data.nestedData().entrySet()) {
                    String nestedTableName = data.tableName() + "_" + entry.getKey();
                    Path nestedPath = outputDirectory.resolve(nestedTableName + ".csv");

                    for (var nestedData : entry.getValue()) {
                        if (nestedData.hasRows()) {
                            bytesWritten += writeRows(nestedPath, nestedData.rows());
                            rowsWritten += nestedData.rows().size();
                        }
                    }
                }
            }

            Duration duration = Duration.between(start, Instant.now());
            return new WriteResult(outputPath, rowsWritten, bytesWritten, duration);

        } catch (IOException e) {
            throw new WriterException("Failed to write CSV file", e);
        }
    }

    private long writeRows(Path outputPath, java.util.List<Map<String, Object>> rows) throws IOException {
        if (rows == null || rows.isEmpty()) {
            return 0;
        }

        // Extract all unique headers from all rows
        Set<String> headers = new LinkedHashSet<>();
        for (var row : rows) {
            headers.addAll(row.keySet());
        }

        boolean fileExists = Files.exists(outputPath);
        boolean writeHeaders = includeHeaders && !fileExists;

        try (BufferedWriter writer = Files.newBufferedWriter(
                outputPath,
                fileExists ? java.nio.file.StandardOpenOption.APPEND : java.nio.file.StandardOpenOption.CREATE
            );
             CSVPrinter csvPrinter = new CSVPrinter(writer, csvFormat)) {

            // Write headers if needed
            if (writeHeaders) {
                csvPrinter.printRecord(headers);
            }

            // Write data rows
            for (var row : rows) {
                for (String header : headers) {
                    Object value = row.get(header);
                    csvPrinter.print(value != null ? value.toString() : "");
                }
                csvPrinter.println();
            }

            csvPrinter.flush();
            return Files.size(outputPath);
        }
    }

    @Override
    public OutputFormat getFormat() {
        return OutputFormat.CSV;
    }

    @Override
    public void flush() throws WriterException {
        // CSV writer flushes immediately, nothing to do
    }

    @Override
    public void close() throws Exception {
        // No resources to close
    }

    /**
     * Builder for creating CsvDataWriter instances
     */
    public static class Builder {
        private Path outputDirectory;
        private CSVFormat csvFormat = CSVFormat.DEFAULT;
        private boolean includeHeaders = true;

        public Builder outputDirectory(Path outputDirectory) {
            this.outputDirectory = outputDirectory;
            return this;
        }

        public Builder csvFormat(CSVFormat csvFormat) {
            this.csvFormat = csvFormat;
            return this;
        }

        public Builder includeHeaders(boolean includeHeaders) {
            this.includeHeaders = includeHeaders;
            return this;
        }

        public CsvDataWriter build() {
            if (outputDirectory == null) {
                throw new IllegalStateException("outputDirectory is required");
            }
            return new CsvDataWriter(outputDirectory, csvFormat, includeHeaders);
        }
    }

    public static Builder builder() {
        return new Builder();
    }
}
