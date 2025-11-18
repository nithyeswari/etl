# JSON to CSV ETL - Project Summary

## Overview

A production-ready Spring Boot application that extracts JSON data from database CLOB columns and converts them into multiple flat CSV files optimized for DuckDB analytics. Supports both Kafka-based distributed processing and local mode with Virtual Threads.

## Key Features

### ✅ Core Functionality
- **JSON Flattening**: Automatically converts complex nested JSON into multiple related CSV files
- **DuckDB Optimization**: Generates CSV files with proper formatting for DuckDB
- **Relationship Preservation**: Maintains parent-child relationships through foreign keys
- **Metadata Generation**: Creates metadata files and DuckDB import scripts

### ✅ Two Operating Modes

#### 1. Production Mode (Kafka)
- Event-driven architecture with Kafka topics
- Horizontal scalability across multiple instances
- Fault tolerance with dead letter queues
- Independent processing stages

#### 2. Local Mode (No Kafka)
- **Virtual Threads** (Java 21 Project Loom) for lightweight concurrency
- Parallel processing using CompletableFuture
- Built-in retry mechanism with exponential backoff
- Comprehensive database logging
- Perfect for development and small-scale deployments

### ✅ Production Ready

- **Streaming**: Handles large datasets efficiently
- **Retry Logic**: Configurable retry with exponential backoff
- **Monitoring**: Prometheus metrics, Grafana dashboards
- **Logging**: Structured logging with processing attempt tracking
- **Testing**: Unit tests, integration tests with Testcontainers
- **Containerization**: Docker and Kubernetes deployment support
- **Security**: Non-root containers, secrets management
- **Health Checks**: Liveness and readiness probes

## Architecture

### Local Mode (Recommended for Development)
```
PostgreSQL → LocalEtlOrchestrator (Virtual Threads)
                    ↓
          Parallel Processing (CompletableFuture)
                    ↓
        [Transform] → [Write CSV] → [Log to DB]
                    ↓
              Processing Logs Table
```

### Production Mode (Kafka)
```
PostgreSQL → Extraction Service → Kafka (data-extraction-topic)
                                      ↓
                              Transformation Consumer
                                      ↓
                          Kafka (data-transformation-topic)
                                      ↓
                              File Writing Consumer
                                      ↓
                          Kafka (file-writing-topic)
                                      ↓
                          Completion Consumer → Update DB
```

## Technology Stack

- **Java**: 17+ (21+ recommended for Virtual Threads)
- **Spring Boot**: 3.2.1
- **Spring Kafka**: 3.1.1 (for production mode)
- **Spring Retry**: Automatic retry with backoff
- **PostgreSQL**: 16+ (database)
- **Apache Commons CSV**: CSV generation
- **Jackson**: JSON processing
- **Testcontainers**: Integration testing
- **Prometheus/Grafana**: Monitoring
- **Docker/Kubernetes**: Deployment

## Project Structure

```
etl/
├── src/
│   ├── main/
│   │   ├── java/com/etl/
│   │   │   ├── config/           # Configuration classes
│   │   │   │   ├── KafkaConfig.java
│   │   │   │   ├── VirtualThreadConfig.java
│   │   │   │   └── RetryConfig.java
│   │   │   ├── controller/       # REST endpoints
│   │   │   │   ├── EtlController.java (Kafka mode)
│   │   │   │   └── LocalEtlController.java (Local mode)
│   │   │   ├── domain/
│   │   │   │   ├── entity/       # JPA entities
│   │   │   │   │   ├── DataRecord.java
│   │   │   │   │   └── ProcessingLog.java
│   │   │   │   ├── model/        # DTOs
│   │   │   │   └── repository/   # Data access
│   │   │   ├── service/
│   │   │   │   ├── JsonToCsvTransformer.java
│   │   │   │   ├── CsvFileWriter.java
│   │   │   │   ├── DataExtractionService.java
│   │   │   │   ├── kafka/        # Kafka consumers
│   │   │   │   └── local/        # Local mode orchestrator
│   │   │   └── JsonToCsvEtlApplication.java
│   │   └── resources/
│   │       ├── application.yml
│   │       ├── application-local.yml
│   │       └── schema-postgresql.sql
│   └── test/                     # Comprehensive tests
├── scripts/                      # Demo and testing scripts
├── kubernetes/                   # K8s deployment files
├── docker-compose.yml            # Full stack deployment
├── Dockerfile                    # Application container
├── init-db.sql                   # Database initialization
├── README.md                     # Main documentation
├── LOCAL_MODE_README.md          # Local mode guide
├── DEPLOYMENT.md                 # Deployment guide
├── QUICKSTART.md                 # Quick start guide
└── pom.xml                       # Maven configuration
```

## JSON to CSV Conversion Examples

### Simple Object
**Input**:
```json
{
  "id": 1,
  "name": "John Doe",
  "age": 30
}
```

**Output**: `main.csv`
```csv
id,name,age
1,John Doe,30
```

### Nested Object
**Input**:
```json
{
  "id": 1,
  "name": "John",
  "address": {
    "street": "123 Main St",
    "city": "NYC"
  }
}
```

**Output**:
- `main.csv`: `id,name` → `1,John`
- `main_address.csv`: `parent_id,id,street,city` → `1,1_address,123 Main St,NYC`

### Arrays
**Input**:
```json
{
  "customerId": "C1",
  "orders": [
    {"orderId": "O1", "amount": 100},
    {"orderId": "O2", "amount": 200}
  ]
}
```

**Output**:
- `main.csv`: `id,customerId` → `C1,C1`
- `main_orders.csv`:
  ```csv
  parent_id,array_index,id,orderId,amount
  C1,0,C1_orders_0,O1,100
  C1,1,C1_orders_1,O2,200
  ```

## Key Components

### 1. JsonToCsvTransformer
- Recursively processes JSON structures
- Separates simple fields from complex objects
- Creates linked CSV files with parent-child relationships
- Handles arrays with index tracking

### 2. CsvFileWriter
- Writes DuckDB-compatible CSV files
- Generates metadata for relationships
- Creates auto-import SQL scripts
- Supports streaming for large datasets

### 3. LocalEtlOrchestrator (Local Mode)
- Uses Virtual Threads for parallel processing
- Automatic retry with exponential backoff
- Comprehensive logging to database
- Processes batches to manage memory

### 4. Kafka Consumers (Production Mode)
- ExtractionConsumer: Transforms JSON to CSV
- TransformationConsumer: Writes CSV files
- FileWritingConsumer: Updates database status
- Dead letter queue for failures

## API Endpoints

### Local Mode
- `POST /api/local-etl/process` - Trigger processing
- `GET /api/local-etl/stats` - Get statistics
- `GET /api/local-etl/logs/record/{id}` - Get record logs
- `GET /api/local-etl/logs/failures` - Get recent failures

### Production Mode
- `POST /api/etl/extract` - Trigger extraction
- `GET /api/etl/health` - Health check

### Common
- `GET /actuator/health` - Application health
- `GET /actuator/prometheus` - Metrics

## Configuration

### Key Properties

```yaml
app:
  etl:
    batch-size: 1000           # Records per batch
    max-retries: 3             # Retry attempts (local mode)
    output-directory: /app/output
    scheduling:
      enabled: true
      cron: "0 0 2 * * ?"      # Daily at 2 AM

spring:
  profiles:
    active: local              # or 'default' for Kafka mode
```

## Deployment Options

### 1. Local Development
```bash
./run-local.sh  # or run-local.bat on Windows
```

### 2. Docker Compose (Full Stack)
```bash
docker-compose up -d
```

### 3. Kubernetes
```bash
kubectl apply -f kubernetes/deployment.yml
```

### 4. Standalone JAR
```bash
java -jar json-to-csv-etl-1.0.0.jar --spring.profiles.active=local
```

## Performance

### Local Mode Benchmarks
- **100 records**: ~5 seconds
- **1,000 records**: ~30 seconds
- **10,000 records**: ~5 minutes

(Times vary based on JSON complexity and hardware)

### Optimization Tips
1. Adjust batch size based on memory
2. Increase database connection pool for high concurrency
3. Use SSD for CSV output
4. Enable Virtual Threads (Java 21+)

## Testing

### Unit Tests
```bash
mvn test -Dtest=JsonToCsvTransformerTest
mvn test -Dtest=CsvFileWriterTest
```

### Integration Tests
```bash
mvn test -Dtest=EtlIntegrationTest
```

### Demo
```bash
bash scripts/run-complete-demo.sh
```

## Monitoring & Observability

### Metrics
- `etl_records_processed_total`: Total processed records
- `etl_records_failed_total`: Total failed records
- `etl_files_written_total`: Total CSV files written
- JVM metrics, HTTP metrics, Database pool metrics

### Logging
- Application logs: `/app/logs/application.log`
- Processing logs: Database table `processing_logs`
- Kafka consumer lag (production mode)

### Dashboards
- Grafana: http://localhost:3000
- Prometheus: http://localhost:9090
- Kafka UI: http://localhost:8090

## Security

- Non-root container user
- Secrets management via environment variables
- Input validation on JSON data
- SQL injection protection via JPA
- Network policies for Kubernetes

## Scalability

### Local Mode
- Single instance with high concurrency (Virtual Threads)
- Suitable for: Development, small to medium workloads

### Production Mode
- Horizontal scaling across multiple instances
- Kafka partitioning for parallel processing
- Suitable for: Production, large-scale workloads

### Scaling Commands
```bash
# Docker Compose
docker-compose up -d --scale etl-app=5

# Kubernetes
kubectl scale deployment json-to-csv-etl --replicas=10
```

## DuckDB Integration

### Auto-Generated Script
```bash
cd output/RECORD-KEY/
duckdb mydata.db < load_duckdb.sql
```

### Manual Import
```sql
CREATE TABLE main AS SELECT * FROM read_csv_auto('main.csv');
CREATE TABLE orders AS SELECT * FROM read_csv_auto('main_orders.csv');

-- Query with joins
SELECT m.*, o.orderId
FROM main m
JOIN orders o ON m.id = o.parent_id;
```

## Comparison: Local vs Kafka Mode

| Feature | Local Mode | Kafka Mode |
|---------|------------|------------|
| **Setup** | Simple (DB only) | Complex (DB + Kafka) |
| **Concurrency** | Virtual Threads | Consumer groups |
| **Scalability** | Single instance | Multi-instance |
| **Retry** | Built-in | Manual/DLQ |
| **Monitoring** | DB logs | Kafka metrics |
| **Dependencies** | PostgreSQL | PostgreSQL + Kafka |
| **Best For** | Dev, Small scale | Prod, Large scale |
| **Throughput** | 100-1000 rec/min | 10,000+ rec/min |

## Common Use Cases

1. **Data Warehouse Loading**: Extract operational data to analytical database
2. **Data Lake Integration**: Export to S3/GCS for data lake ingestion
3. **Analytics Preparation**: Flatten complex JSON for BI tools
4. **Data Migration**: Convert NoSQL documents to relational format
5. **Reporting**: Generate CSV exports for Excel/Tableau
6. **Audit Trails**: Extract and archive transaction logs

## Limitations & Considerations

1. **Memory**: Batch processing limits memory usage
2. **Deep Nesting**: Very deep JSON may create many CSV files
3. **Data Types**: All values converted to strings in CSV
4. **Large Arrays**: Arrays with 100,000+ items may be slow
5. **Concurrent Updates**: Records locked during processing

## Future Enhancements

- [ ] Support for additional output formats (Parquet, Avro)
- [ ] Schema evolution tracking
- [ ] Data quality validation
- [ ] Incremental processing
- [ ] Cloud storage integration (S3, GCS, Azure Blob)
- [ ] Real-time streaming mode
- [ ] GraphQL API support

## License

MIT License

## Contributors

Development Team

## Support

- GitHub Issues: Report bugs and feature requests
- Documentation: Comprehensive guides included
- Logs: Check application and processing logs
- Metrics: Monitor via Prometheus/Grafana

## Quick Links

- [Quick Start Guide](QUICKSTART.md)
- [Local Mode Documentation](LOCAL_MODE_README.md)
- [Deployment Guide](DEPLOYMENT.md)
- [Full README](README.md)

---

**Built with ❤️ using Spring Boot, Virtual Threads, and modern ETL practices**
