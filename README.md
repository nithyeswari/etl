# Modern ETL Pipeline - Java 21

A high-performance, modern ETL (Extract, Transform, Load) pipeline built with **Java 21** features, emphasizing clean architecture, parallel processing with Virtual Threads, and pluggability. Designed for extracting JSON from databases and converting to CSV files (or other formats) with **no JPA overhead**.

## 🚀 Key Features

- ✅ **Java 21 Virtual Threads** - Lightweight concurrency for massive parallelism
- ✅ **Contract-Driven Design** - Interface-based architecture for flexibility
- ✅ **Layered Architecture** - Clean separation of concerns
- ✅ **No JPA Overhead** - Lightweight JDBC for optimal ETL performance
- ✅ **Parallel Processing** - Efficient multi-core utilization with structured concurrency
- ✅ **Pluggable Components** - Easy to extend and customize
- ✅ **Immutable Data Models** - Using Java Records
- ✅ **Type-Safe Configuration** - Modern Java features

## 🏗️ Architecture

See [ARCHITECTURE.md](ARCHITECTURE.md) for detailed architecture documentation.

### Layered Design

```
┌────────────────────────────────────┐
│        REST API Layer              │  ← EtlRestController
├────────────────────────────────────┤
│     Orchestration Layer            │  ← PipelineOrchestrator
├────────────────────────────────────┤
│   ETL Pipeline (Extract → Transform → Load)
│   ├─ DataSource (Extract)         │  ← JdbcDataSource
│   ├─ Transformer (Transform)      │  ← JsonToFlatTransformer
│   └─ DataWriter (Load)            │  ← CsvDataWriter
├────────────────────────────────────┤
│    Infrastructure Layer            │  ← JDBC, Parallel Processing
└────────────────────────────────────┘
```

### Core Contracts (Interfaces)

1. **DataSource** - Pluggable data extraction (JDBC, Files, APIs, Kafka)
2. **Transformer** - Composable data transformation (JSON→Flat, XML→JSON, etc.)
3. **DataWriter** - Flexible output writers (CSV, Parquet, JSON, etc.)
4. **Pipeline** - ETL orchestration with parallel execution

## Features

- **Streaming Processing**: Handles large datasets efficiently using Java Streams and pagination
- **Event-Driven Architecture**: Kafka-based pipeline for scalability and fault tolerance
- **Nested JSON Flattening**: Automatically converts complex JSON structures into multiple related CSV files
- **DuckDB Optimization**: Generates CSV files optimized for DuckDB with proper quoting and encoding
- **Fault Tolerance**: Dead letter queue for failed messages, manual acknowledgment, retry logic
- **Production Ready**: Docker containerization, Kubernetes deployment, monitoring with Prometheus/Grafana
- **Comprehensive Testing**: Unit tests, integration tests with Testcontainers

## JSON to CSV Conversion Strategy

The service intelligently flattens complex JSON structures:

1. **Simple Properties** → Main CSV file
2. **Nested Objects** → Separate CSV files with `parent_id` foreign key
3. **Arrays** → Separate CSV files with `parent_id` and `array_index`

### Example

**Input JSON:**
```json
{
  "customerId": "CUST-001",
  "name": "ACME Corp",
  "orders": [
    {
      "orderId": "ORD-001",
      "amount": 1500,
      "items": [
        {"productId": "P1", "quantity": 2}
      ]
    }
  ]
}
```

**Output CSV Files:**
- `main.csv`: Customer data
- `main_orders.csv`: Orders with parent_id linking to customer
- `main_orders_items.csv`: Order items with parent_id linking to orders

## Prerequisites

- Java 17+
- Maven 3.9+
- Docker & Docker Compose
- PostgreSQL 16+ (or use Docker)
- Apache Kafka 3.6+ (or use Docker)

## Quick Start

### 1. Using Docker Compose (Recommended)

```bash
# Build and start all services
docker-compose up -d

# View logs
docker-compose logs -f etl-app

# Stop services
docker-compose down
```

Services will be available at:
- Application: http://localhost:8080
- Kafka UI: http://localhost:8090
- Prometheus: http://localhost:9090
- Grafana: http://localhost:3000 (admin/admin)

### 2. Local Development

```bash
# Start infrastructure (PostgreSQL + Kafka)
docker-compose up -d postgres kafka zookeeper

# Build application
mvn clean package

# Run application
java -jar target/json-to-csv-etl-1.0.0.jar

# Or using Maven
mvn spring-boot:run
```

## Configuration

Key configuration properties in `application.yml`:

```yaml
app:
  etl:
    batch-size: 1000              # Records per batch
    output-directory: /app/output # CSV output location
    scheduling:
      enabled: true               # Enable scheduled extraction
      cron: "0 0 2 * * ?"        # Daily at 2 AM

  kafka:
    topics:
      data-extraction: data-extraction-topic
      data-transformation: data-transformation-topic
      file-writing: file-writing-topic
```

### Environment Variables

| Variable | Description | Default |
|----------|-------------|---------|
| `DB_URL` | Database JDBC URL | `jdbc:postgresql://localhost:5432/etldb` |
| `DB_USERNAME` | Database username | `etluser` |
| `DB_PASSWORD` | Database password | `etlpass` |
| `KAFKA_BOOTSTRAP_SERVERS` | Kafka brokers | `localhost:9092` |
| `ETL_BATCH_SIZE` | Records per batch | `1000` |
| `OUTPUT_DIRECTORY` | CSV output path | `/app/output` |
| `SCHEDULING_ENABLED` | Enable scheduled jobs | `true` |

## API Endpoints

### Trigger Manual Extraction
```bash
POST /api/etl/extract
```

Example:
```bash
curl -X POST http://localhost:8080/api/etl/extract
```

### Health Check
```bash
GET /api/etl/health
GET /actuator/health
```

### Metrics (Prometheus)
```bash
GET /actuator/prometheus
```

## Database Schema

```sql
CREATE TABLE data_records (
    id BIGSERIAL PRIMARY KEY,
    record_key VARCHAR(255) UNIQUE NOT NULL,
    json_data TEXT NOT NULL,
    processed BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP,
    processed_at TIMESTAMP,
    version BIGINT DEFAULT 0
);
```

## Testing

```bash
# Run all tests
mvn test

# Run only unit tests
mvn test -Dtest=*Test

# Run only integration tests
mvn test -Dtest=*IntegrationTest

# With coverage
mvn test jacoco:report
```

## Production Deployment

### Kubernetes

```bash
# Build Docker image
docker build -t json-to-csv-etl:1.0.0 .

# Apply Kubernetes manifests
kubectl apply -f kubernetes/deployment.yml

# Check deployment status
kubectl get pods -l app=json-to-csv-etl

# View logs
kubectl logs -f deployment/json-to-csv-etl
```

### Scaling

The application is designed to scale horizontally:

```bash
# Docker Compose
docker-compose up -d --scale etl-app=3

# Kubernetes
kubectl scale deployment json-to-csv-etl --replicas=5
```

## Monitoring

### Prometheus Metrics

The application exposes custom metrics:
- `etl_records_processed_total`: Total records processed
- `etl_records_failed_total`: Total failed records
- `etl_files_written_total`: Total CSV files written
- JVM metrics, HTTP metrics, Kafka consumer lag

### Grafana Dashboards

Import the Spring Boot dashboard:
1. Access Grafana at http://localhost:3000
2. Add Prometheus datasource (http://prometheus:9090)
3. Import dashboard ID: 4701 (JVM Micrometer)

## DuckDB Integration

After CSV files are generated, load them into DuckDB:

```bash
# Use the auto-generated script
cd /app/output/RECORD_KEY/
duckdb mydata.db < load_duckdb.sql

# Or manually
duckdb mydata.db
> CREATE TABLE customers AS SELECT * FROM read_csv_auto('main.csv');
> CREATE TABLE orders AS SELECT * FROM read_csv_auto('main_orders.csv');
```

## Extending the Pipeline

The architecture supports easy extension with new processing stages:

1. **Create a new Kafka topic** in `KafkaTopicConfig.java`
2. **Create a consumer** that listens to existing topics
3. **Add your processing logic**
4. **Publish to the next topic** or complete the flow

Example:
```java
@KafkaListener(topics = "data-transformation-topic")
public void processTransformation(TransformationMessage message) {
    // Add custom logic here (e.g., data validation, enrichment)
    customProcessor.process(message);
    kafkaTemplate.send("custom-topic", result);
}
```

## Troubleshooting

### Kafka Connection Issues
```bash
# Check Kafka is running
docker-compose ps kafka

# View Kafka logs
docker-compose logs kafka

# Verify topics created
docker-compose exec kafka kafka-topics --list --bootstrap-server localhost:9092
```

### Database Connection Issues
```bash
# Check PostgreSQL is running
docker-compose ps postgres

# Connect to database
docker-compose exec postgres psql -U etluser -d etldb

# Verify data
SELECT COUNT(*) FROM data_records WHERE processed = FALSE;
```

### Application Logs
```bash
# Docker Compose
docker-compose logs -f etl-app

# Kubernetes
kubectl logs -f deployment/json-to-csv-etl

# Local file
tail -f /app/logs/application.log
```

## Performance Tuning

### Database
- Adjust `hikari.maximum-pool-size` for database connection pooling
- Increase `hibernate.jdbc.fetch_size` for larger result sets

### Kafka
- Increase `spring.kafka.listener.concurrency` for parallel processing
- Adjust `max.poll.records` for batch size

### JVM
```bash
JAVA_OPTS="-Xms2g -Xmx4g -XX:+UseG1GC -XX:MaxGCPauseMillis=200"
```

## License

MIT License

## Support

For issues and questions:
- GitHub Issues: [project-repo/issues]
- Documentation: [project-docs]
