# ETL Architecture - Modern Java 21 Design

## Overview

This ETL application is built with **Java 21** features, emphasizing:
- ✅ **Contract-driven design** with interfaces
- ✅ **Layered architecture** for separation of concerns
- ✅ **Pluggability** for easy extension
- ✅ **Parallel processing** with Virtual Threads
- ✅ **No JPA overhead** - using lightweight JDBC
- ✅ **Immutability** with Records

## Architecture Layers

```
┌─────────────────────────────────────────────────┐
│              API Layer                          │
│         (REST Controllers)                      │
└─────────────────────────────────────────────────┘
                    ↓
┌─────────────────────────────────────────────────┐
│         Orchestration Layer                     │
│        (Pipeline Coordination)                  │
└─────────────────────────────────────────────────┘
                    ↓
┌──────────────┬──────────────┬──────────────────┐
│  Extract     │  Transform   │    Load          │
│ (DataSource) │ (Transformer)│  (DataWriter)    │
└──────────────┴──────────────┴──────────────────┘
                    ↓
┌─────────────────────────────────────────────────┐
│         Infrastructure Layer                    │
│  (JDBC, File I/O, Parallel Processing)         │
└─────────────────────────────────────────────────┘
```

## Core Contracts (Interfaces)

### 1. **DataSource** - Extract Layer
Contract for reading data from sources.

```java
public interface DataSource<T> {
    Stream<DataRecord> streamUnprocessed();
    void markAsProcessed(Long recordId);
    long countUnprocessed();
}
```

**Implementations:**
- `JdbcDataSource` - JDBC-based source (current)
- Future: `FileDataSource`, `ApiDataSource`, `KafkaDataSource`

### 2. **Transformer** - Transform Layer
Contract for transforming data.

```java
@FunctionalInterface
public interface Transformer {
    TransformedData transform(DataRecord record);
}
```

**Implementations:**
- `JsonToFlatTransformer` - Flattens JSON
- `JsonFlattener` - Core flattening logic
- `TransformerChain` - Composable transformers

### 3. **DataWriter** - Load Layer
Contract for writing output.

```java
public interface DataWriter extends AutoCloseable {
    WriteResult write(TransformedData data);
    OutputFormat getFormat();
}
```

**Implementations:**
- `CsvDataWriter` - CSV output (current)
- Future: `ParquetWriter`, `JsonWriter`, `DatabaseWriter`

### 4. **Pipeline** - Orchestration
Contract for ETL pipeline execution.

```java
public interface Pipeline {
    PipelineResult execute();
    CompletableFuture<PipelineResult> executeAsync();
}
```

**Implementations:**
- `EtlPipeline` - Main pipeline orchestrator

## Java 21 Features Used

### 1. **Records** (Immutable Data)
```java
public record DataRecord(
    Long id,
    String recordKey,
    String jsonData,
    Instant createdAt,
    RecordMetadata metadata
) {}
```

Benefits:
- Immutable by default
- Automatic equals/hashCode/toString
- Compact syntax

### 2. **Virtual Threads** (Lightweight Concurrency)
```java
ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
```

Benefits:
- Millions of threads possible
- Perfect for I/O-bound operations
- No thread pool tuning needed

### 3. **Pattern Matching** (Switch Expressions)
```java
return switch (config.type()) {
    case FLAT -> new JsonToFlatTransformer(objectMapper, false);
    case NESTED_ARRAYS -> new JsonToFlatTransformer(objectMapper, true);
    case CUSTOM -> throw new UnsupportedOperationException();
};
```

### 4. **Sealed Types** (Controlled Hierarchy)
```java
public sealed interface DataFormat
    permits CsvFormat, JsonFormat, ParquetFormat {}
```

### 5. **Text Blocks** (Multiline Strings)
```java
String sql = """
    SELECT id, record_key, json_data
    FROM data_records
    WHERE processed = false
    """;
```

## Parallel Processing Architecture

### Strategy
1. **Virtual Threads** for I/O operations (DB reads, file writes)
2. **Parallel Streams** for CPU-bound transformations
3. **Structured Concurrency** for coordinated tasks

### Components

#### VirtualThreadExecutor
```java
public <T, R> List<R> processParallel(Stream<T> items, Function<T, R> processor) {
    return items.parallel()
                .map(processor)
                .toList();
}
```

#### StructuredTaskScope
```java
try (var scope = StructuredTaskScope.<Result>open()) {
    var task1 = scope.fork(() -> processData1());
    var task2 = scope.fork(() -> processData2());
    scope.join();
    return List.of(task1.get(), task2.get());
}
```

#### ParallelStreamProcessor
```java
var processor = new ParallelStreamProcessor<>(parallelism, batchSize);
var results = processor.processWithResult(stream, this::transform);
```

## No JPA - Why JDBC?

### JPA Overhead (Removed)
- ❌ Entity lifecycle management
- ❌ Change tracking
- ❌ First/Second level cache
- ❌ Lazy loading
- ❌ Persistence context
- ❌ Complex query generation

### JDBC Benefits (Current)
- ✅ **Lightweight** - Direct SQL execution
- ✅ **Streaming** - Process millions of rows
- ✅ **No overhead** - Read once, mark processed
- ✅ **Simple** - No entity mapping complexity
- ✅ **Fast** - Optimal for read-only operations

### Code Comparison

**Before (JPA):**
```java
@Repository
public interface DataRecordRepository extends JpaRepository<DataRecord, Long> {
    @Query("SELECT dr FROM DataRecord dr WHERE dr.processed = false")
    Stream<DataRecord> streamUnprocessed();
}
```

**After (JDBC):**
```java
public Stream<DataRecord> streamUnprocessed() {
    String sql = "SELECT id, record_key, json_data FROM data_records WHERE processed = false";
    return jdbcTemplate.queryForStream(sql, new DataRecordRowMapper());
}
```

## Factory Pattern for Pluggability

### DataSourceFactory
```java
public DataSource<DataRecord> createJdbcSource(String tableName) {
    return new JdbcDataSource.Builder()
        .jdbcTemplate(jdbcTemplate)
        .tableName(tableName)
        .build();
}
```

### TransformerFactory
```java
public Transformer createJsonToFlatTransformer() {
    return new JsonToFlatTransformer(objectMapper, false);
}
```

### WriterFactory
```java
public DataWriter createCsvWriter(Path outputDirectory) {
    return CsvDataWriter.builder()
        .outputDirectory(outputDirectory)
        .build();
}
```

## Usage Examples

### Example 1: Simple Pipeline
```java
var pipeline = EtlPipeline.builder()
    .dataSource(dataSourceFactory.createJdbcSource("users"))
    .transformer(transformerFactory.createJsonToFlatTransformer())
    .writer(writerFactory.createCsvWriter())
    .parallelism(8)
    .batchSize(1000)
    .build();

var result = pipeline.execute();
```

### Example 2: Multiple Tables in Parallel
```java
var configs = List.of(
    PipelineConfig.defaults("users"),
    PipelineConfig.defaults("orders"),
    PipelineConfig.defaults("products")
);

var results = orchestrator.executeMultiplePipelines(configs);
```

### Example 3: REST API
```bash
curl -X POST http://localhost:8080/api/v1/etl/execute \
  -H "Content-Type: application/json" \
  -d '{
    "tableName": "data_records",
    "keyColumn": "record_key",
    "jsonColumn": "json_data",
    "extractNestedArrays": true,
    "parallelism": 8,
    "batchSize": 1000
  }'
```

## Performance Characteristics

### Throughput
- **Virtual Threads**: 10,000+ concurrent operations
- **Batch Processing**: 1,000 records/batch
- **Parallel Streams**: N-way parallelism (CPU cores)

### Memory
- **Streaming**: Constant memory usage
- **No Entity Cache**: Minimal heap pressure
- **Virtual Threads**: ~1KB stack per thread

### Scalability
- Horizontal: Run multiple pipelines
- Vertical: Increase parallelism
- I/O bound: Virtual threads scale linearly

## Extension Points

### Add New Data Source
```java
public class KafkaDataSource implements DataSource<DataRecord> {
    @Override
    public Stream<DataRecord> streamUnprocessed() {
        // Kafka consumer implementation
    }
}
```

### Add New Transformer
```java
public class XmlToJsonTransformer implements Transformer {
    @Override
    public TransformedData transform(DataRecord record) {
        // XML transformation logic
    }
}
```

### Add New Writer
```java
public class ParquetDataWriter implements DataWriter {
    @Override
    public WriteResult write(TransformedData data) {
        // Parquet writing logic
    }
}
```

## Best Practices

1. **Use Records** for immutable data models
2. **Use Virtual Threads** for I/O operations
3. **Use Interfaces** for all core contracts
4. **Use Factories** for object creation
5. **Use Builders** for complex objects
6. **Use Streams** for data processing
7. **Use CompletableFuture** for async operations
8. **Avoid JPA** for read-only ETL workloads

## Dependencies

**Core:**
- Spring Boot 3.2.1 (requires Java 17+)
- Java 21 (for Virtual Threads, Records, Pattern Matching)

**Data:**
- Spring JDBC (lightweight data access)
- PostgreSQL Driver

**Processing:**
- Jackson (JSON parsing)
- Commons CSV (CSV writing)

**No Longer Needed:**
- ❌ Spring Data JPA
- ❌ Hibernate
- ❌ Entity Managers
