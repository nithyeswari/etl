package com.etl.infrastructure.writer;

import com.etl.core.contract.DataWriter;
import org.apache.commons.csv.CSVFormat;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

/**
 * Factory for creating DataWriter instances.
 * Provides pluggability for different output formats.
 */
@Component
public class WriterFactory {

    private final Path defaultOutputDirectory;

    public WriterFactory(@Value("${etl.output.directory:./output}") String outputDirectory) {
        this.defaultOutputDirectory = Path.of(outputDirectory);
    }

    /**
     * Create a CSV writer with default configuration
     */
    public DataWriter createCsvWriter() {
        return CsvDataWriter.builder()
            .outputDirectory(defaultOutputDirectory)
            .build();
    }

    /**
     * Create a CSV writer with custom output directory
     */
    public DataWriter createCsvWriter(Path outputDirectory) {
        return CsvDataWriter.builder()
            .outputDirectory(outputDirectory)
            .build();
    }

    /**
     * Create a CSV writer from configuration
     */
    public DataWriter createCsvWriter(WriterConfig config) {
        return CsvDataWriter.builder()
            .outputDirectory(config.outputDirectory() != null ? config.outputDirectory() : defaultOutputDirectory)
            .csvFormat(config.csvFormat() != null ? config.csvFormat() : CSVFormat.DEFAULT)
            .includeHeaders(config.includeHeaders())
            .build();
    }

    /**
     * Create a writer based on format type
     */
    public DataWriter createWriter(DataWriter.OutputFormat format) {
        return switch (format) {
            case CSV -> createCsvWriter();
            case JSON, PARQUET, AVRO, ORC -> throw new UnsupportedOperationException("Format not yet supported: " + format);
        };
    }

    /**
     * Configuration record for writer creation
     */
    public record WriterConfig(
        Path outputDirectory,
        CSVFormat csvFormat,
        boolean includeHeaders,
        DataWriter.OutputFormat format
    ) {
        public WriterConfig {
            if (format == null) {
                format = DataWriter.OutputFormat.CSV;
            }
        }

        public static WriterConfig defaults() {
            return new WriterConfig(null, CSVFormat.DEFAULT, true, DataWriter.OutputFormat.CSV);
        }

        public static WriterConfig csv(Path outputDirectory) {
            return new WriterConfig(outputDirectory, CSVFormat.DEFAULT, true, DataWriter.OutputFormat.CSV);
        }
    }
}
