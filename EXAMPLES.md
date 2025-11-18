# Usage Examples

## Table of Contents
- [Programmatic Usage](#programmatic-usage)
- [REST API Usage](#rest-api-usage)
- [Custom Components](#custom-components)
- [Advanced Patterns](#advanced-patterns)

## Programmatic Usage

### Example 1: Simple Pipeline Execution

```java
import com.etl.infrastructure.pipeline.PipelineOrchestrator;
import org.springframework.beans.factory.annotation.Autowired;

@Service
public class EtlService {

    @Autowired
    private PipelineOrchestrator orchestrator;

    public void processUsersTable() throws Pipeline.PipelineException {
        // Create simple configuration using defaults
        var config = PipelineOrchestrator.PipelineConfig.defaults("users");

        // Execute pipeline
        var result = orchestrator.executePipeline(config);

        // Log results
        System.out.println("Success! Processed: " + result.recordsProcessed());
        System.out.println("Duration: " + result.duration());
        System.out.println("Success Rate: " + result.successRate() + "%");
    }
}
```

### Example 2: Custom Configuration

```java
public void processWithCustomSettings() throws Pipeline.PipelineException {
    var config = new PipelineOrchestrator.PipelineConfig(
        "data_records",                    // table name
        "record_key",                       // key column
        "json_payload",                     // JSON column (custom name)
        "is_processed",                     // processed flag (custom name)
        500,                                // fetch size
        TransformationType.NESTED_ARRAYS,   // extract nested arrays
        Path.of("/data/output"),           // output directory
        16,                                 // parallelism (16 threads)
        5000                                // batch size (5000 records)
    );

    var result = orchestrator.executePipeline(config);
}
```

### Example 3: Async Execution with Callback

```java
public void processAsync() {
    var config = PipelineOrchestrator.PipelineConfig.defaults("orders");

    orchestrator.executePipelineAsync(config)
        .thenAccept(result -> {
            System.out.println("Pipeline completed!");
            System.out.println("Processed: " + result.recordsProcessed());
        })
        .exceptionally(error -> {
            System.err.println("Pipeline failed: " + error.getMessage());
            return null;
        });
}
```

### Example 4: Multiple Tables in Parallel

```java
public void processMultipleTables() {
    var configs = List.of(
        PipelineOrchestrator.PipelineConfig.defaults("users"),
        PipelineOrchestrator.PipelineConfig.defaults("orders"),
        PipelineOrchestrator.PipelineConfig.defaults("products"),
        PipelineOrchestrator.PipelineConfig.defaults("inventory")
    );

    // Execute all pipelines in parallel using virtual threads
    var results = orchestrator.executeMultiplePipelines(configs);

    // Aggregate results
    long totalProcessed = results.stream()
        .mapToLong(Pipeline.PipelineResult::recordsProcessed)
        .sum();

    System.out.println("Total records processed: " + totalProcessed);
}
```

## REST API Usage

### Example 5: Simple REST Execution

```bash
# Execute single table ETL
curl -X POST http://localhost:8080/api/v1/etl/execute \
  -H "Content-Type: application/json" \
  -d '{
    "tableName": "users",
    "parallelism": 8,
    "batchSize": 1000
  }'
```

**Response:**
```json
{
  "success": true,
  "message": "Pipeline completed successfully",
  "recordsProcessed": 10000,
  "recordsFailed": 0,
  "durationMs": 2500,
  "successRate": 100.0
}
```

### Example 6: Advanced REST Configuration

```bash
curl -X POST http://localhost:8080/api/v1/etl/execute \
  -H "Content-Type: application/json" \
  -d '{
    "tableName": "complex_data",
    "keyColumn": "id",
    "jsonColumn": "payload",
    "processedColumn": "etl_processed",
    "fetchSize": 500,
    "extractNestedArrays": true,
    "outputDirectory": "/data/exports",
    "parallelism": 16,
    "batchSize": 5000
  }'
```

### Example 7: Async Execution

```bash
# Start async execution
curl -X POST http://localhost:8080/api/v1/etl/execute-async \
  -H "Content-Type: application/json" \
  -d '{
    "tableName": "large_dataset",
    "parallelism": 32
  }'
```

**Response:**
```json
{
  "success": true,
  "message": "Pipeline execution started"
}
```

### Example 8: Batch Processing

```bash
# Process multiple tables at once
curl -X POST http://localhost:8080/api/v1/etl/execute-batch \
  -H "Content-Type: application/json" \
  -d '[
    {
      "tableName": "users",
      "parallelism": 4,
      "batchSize": 2000
    },
    {
      "tableName": "orders",
      "parallelism": 8,
      "batchSize": 5000,
      "extractNestedArrays": true
    },
    {
      "tableName": "products",
      "parallelism": 4
    }
  ]'
```

### Example 9: Monitoring

```bash
# Check active pipelines
curl http://localhost:8080/api/v1/etl/status

# Stop all pipelines
curl -X POST http://localhost:8080/api/v1/etl/stop
```

## Custom Components

### Example 10: Custom Data Source

```java
package com.mycompany.datasource;

import com.etl.core.contract.DataSource;
import com.etl.core.model.DataRecord;

/**
 * Custom data source that reads from CSV files
 */
public class CsvFileDataSource implements DataSource<DataRecord> {

    private final Path csvFilePath;
    private final Set<Long> processedIds = ConcurrentHashMap.newKeySet();

    public CsvFileDataSource(Path csvFilePath) {
        this.csvFilePath = csvFilePath;
    }

    @Override
    public Stream<DataRecord> streamUnprocessed() {
        try {
            return Files.lines(csvFilePath)
                .skip(1) // Skip header
                .map(this::parseLine)
                .filter(record -> !processedIds.contains(record.id()));
        } catch (IOException e) {
            throw new RuntimeException("Failed to read CSV", e);
        }
    }

    @Override
    public void markAsProcessed(Long recordId) {
        processedIds.add(recordId);
    }

    @Override
    public void markAsProcessedBatch(Collection<Long> recordIds) {
        processedIds.addAll(recordIds);
    }

    @Override
    public long countUnprocessed() {
        return streamUnprocessed().count();
    }

    @Override
    public String getSourceIdentifier() {
        return csvFilePath.getFileName().toString();
    }

    private DataRecord parseLine(String line) {
        String[] parts = line.split(",");
        return DataRecord.of(
            Long.parseLong(parts[0]),
            parts[1],
            parts[2]  // JSON data
        );
    }
}
```

### Example 11: Custom Transformer

```java
package com.mycompany.transformer;

import com.etl.core.contract.Transformer;
import com.etl.core.model.DataRecord;
import com.etl.core.model.TransformedData;

/**
 * Custom transformer that applies business logic
 */
public class EnrichedTransformer implements Transformer {

    private final Transformer baseTransformer;
    private final EnrichmentService enrichmentService;

    public EnrichedTransformer(Transformer baseTransformer, EnrichmentService service) {
        this.baseTransformer = baseTransformer;
        this.enrichmentService = service;
    }

    @Override
    public TransformedData transform(DataRecord record) throws TransformationException {
        // First, do base transformation
        TransformedData base = baseTransformer.transform(record);

        // Then enrich the data
        var enrichedRows = base.rows().stream()
            .map(this::enrichRow)
            .toList();

        return new TransformedData(
            base.tableName(),
            enrichedRows,
            base.nestedData(),
            base.metadata()
        );
    }

    private Map<String, Object> enrichRow(Map<String, Object> row) {
        var enriched = new LinkedHashMap<>(row);

        // Add computed fields
        enriched.put("processed_date", LocalDate.now());
        enriched.put("data_version", "1.0");

        // Call external service for enrichment
        String customerId = (String) row.get("customer_id");
        if (customerId != null) {
            var customerData = enrichmentService.getCustomerData(customerId);
            enriched.put("customer_segment", customerData.segment());
            enriched.put("customer_tier", customerData.tier());
        }

        return enriched;
    }
}
```

### Example 12: Custom Writer (Parquet)

```java
package com.mycompany.writer;

import com.etl.core.contract.DataWriter;
import com.etl.core.model.TransformedData;

/**
 * Custom writer that outputs Parquet files
 */
public class ParquetDataWriter implements DataWriter {

    private final Path outputDirectory;

    public ParquetDataWriter(Path outputDirectory) {
        this.outputDirectory = outputDirectory;
    }

    @Override
    public WriteResult write(TransformedData data) throws WriterException {
        Instant start = Instant.now();

        try {
            Path outputPath = outputDirectory.resolve(data.tableName() + ".parquet");

            // Create Parquet writer configuration
            var schema = createSchema(data.rows().get(0));

            try (var writer = createParquetWriter(outputPath, schema)) {
                for (var row : data.rows()) {
                    writer.write(row);
                }
            }

            long bytesWritten = Files.size(outputPath);
            Duration duration = Duration.between(start, Instant.now());

            return new WriteResult(outputPath, data.rows().size(), bytesWritten, duration);

        } catch (IOException e) {
            throw new WriterException("Failed to write Parquet file", e);
        }
    }

    @Override
    public OutputFormat getFormat() {
        return OutputFormat.PARQUET;
    }

    @Override
    public void flush() throws WriterException {
        // Parquet flushes automatically
    }

    @Override
    public void close() throws Exception {
        // No resources to close
    }

    private Schema createSchema(Map<String, Object> sample) {
        // Infer schema from sample row
        // Implementation details...
    }
}
```

## Advanced Patterns

### Example 13: Transformer Chain

```java
public void useTransformerChain() {
    // Build a chain of transformers
    var chain = TransformerChain.builder()
        .add(new JsonToFlatTransformer(objectMapper))
        .add(new DataValidationTransformer())
        .add(new DataEnrichmentTransformer())
        .add(new DataCleaningTransformer())
        .build();

    // Use in pipeline
    var pipeline = EtlPipeline.builder()
        .dataSource(dataSource)
        .transformer(chain)
        .writer(writer)
        .build();
}
```

### Example 14: Conditional Transformation

```java
// Transform only records matching a condition
var conditionalTransformer = Transformer.when(
    record -> record.metadata().tableName().equals("users"),
    new UserSpecificTransformer()
);
```

### Example 15: Using Structured Concurrency

```java
import com.etl.infrastructure.parallel.StructuredTaskScope;

public void processWithStructuredConcurrency() throws Exception {
    try (var scope = StructuredTaskScope.<TransformedData>open()) {

        // Fork multiple transformation tasks
        var task1 = scope.fork(() -> transformer.transform(record1));
        var task2 = scope.fork(() -> transformer.transform(record2));
        var task3 = scope.fork(() -> transformer.transform(record3));

        // Wait for all to complete
        scope.join();

        // Collect results
        var results = List.of(
            task1.get(),
            task2.get(),
            task3.get()
        );

        // Process results
        results.forEach(writer::write);
    }
}
```

### Example 16: Virtual Thread Executor

```java
import com.etl.infrastructure.parallel.VirtualThreadExecutor;

public void useVirtualThreads() {
    var executor = new VirtualThreadExecutor(16);

    // Process items in parallel
    var records = dataSource.streamUnprocessed().toList();

    var results = executor.processWithErrorHandling(
        records.stream(),
        this::transformRecord
    );

    // Handle successes and failures
    results.stream()
        .filter(VirtualThreadExecutor.ProcessResult::isSuccess)
        .map(VirtualThreadExecutor.ProcessResult::result)
        .forEach(writer::write);

    results.stream()
        .filter(VirtualThreadExecutor.ProcessResult::isFailure)
        .forEach(error -> logger.error("Failed", error.error()));
}
```

### Example 17: Batched Processing

```java
import com.etl.infrastructure.parallel.ParallelStreamProcessor;

public void processBatched() {
    var processor = new ParallelStreamProcessor<>(8, 1000);

    var result = processor.processBatched(
        dataSource.streamUnprocessed(),
        batch -> {
            // Process entire batch at once
            return batch.stream()
                .map(transformer::transform)
                .toList();
        }
    );
}
```

### Example 18: Factory-Based Component Creation

```java
@Service
public class CustomEtlService {

    @Autowired
    private DataSourceFactory dataSourceFactory;

    @Autowired
    private TransformerFactory transformerFactory;

    @Autowired
    private WriterFactory writerFactory;

    public void runCustomPipeline() {
        // Create components using factories
        var dataSource = dataSourceFactory.createJdbcSource("custom_table");
        var transformer = transformerFactory.createJsonTransformerWithNestedArrays();
        var writer = writerFactory.createCsvWriter(Path.of("/custom/output"));

        // Build and execute pipeline
        var pipeline = EtlPipeline.builder()
            .dataSource(dataSource)
            .transformer(transformer)
            .writer(writer)
            .parallelism(32)
            .batchSize(10000)
            .build();

        var result = pipeline.execute();
    }
}
```

### Example 19: Error Handling and Retry

```java
public void processWithRetry() {
    var config = PipelineOrchestrator.PipelineConfig.defaults("users");

    int maxRetries = 3;
    int attempt = 0;
    Pipeline.PipelineResult result = null;

    while (attempt < maxRetries) {
        try {
            result = orchestrator.executePipeline(config);
            if (result.isSuccessful()) {
                break;
            }
        } catch (Pipeline.PipelineException e) {
            attempt++;
            if (attempt >= maxRetries) {
                throw new RuntimeException("Pipeline failed after " + maxRetries + " attempts", e);
            }
            // Exponential backoff
            Thread.sleep(1000 * (long) Math.pow(2, attempt));
        }
    }
}
```

### Example 20: Monitoring and Metrics

```java
@Service
public class MonitoredEtlService {

    @Autowired
    private PipelineOrchestrator orchestrator;

    @Autowired
    private MeterRegistry meterRegistry;

    public void processWithMetrics(String tableName) {
        var timer = Timer.sample();

        try {
            var config = PipelineOrchestrator.PipelineConfig.defaults(tableName);
            var result = orchestrator.executePipeline(config);

            // Record metrics
            timer.stop(meterRegistry.timer("etl.pipeline.duration", "table", tableName));

            meterRegistry.counter("etl.records.processed", "table", tableName)
                .increment(result.recordsProcessed());

            meterRegistry.counter("etl.records.failed", "table", tableName)
                .increment(result.recordsFailed());

            meterRegistry.gauge("etl.success.rate", result.successRate());

        } catch (Exception e) {
            meterRegistry.counter("etl.pipeline.failures", "table", tableName).increment();
            throw e;
        }
    }
}
```

## Summary

These examples demonstrate:

1. ✅ Simple and advanced programmatic usage
2. ✅ REST API integration
3. ✅ Creating custom components (DataSource, Transformer, Writer)
4. ✅ Advanced patterns (chains, conditionals, batching)
5. ✅ Virtual Threads and Structured Concurrency
6. ✅ Error handling and retry logic
7. ✅ Monitoring and metrics

The architecture's pluggability makes it easy to extend with custom logic while maintaining clean separation of concerns.
