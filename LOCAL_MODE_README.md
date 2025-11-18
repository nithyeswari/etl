# Local Mode - No Kafka Required

This document explains how to run the ETL service in local mode without Kafka, using Spring Boot's Virtual Threads and async processing.

## Features

- **No Kafka Dependency**: Runs without Kafka broker
- **Virtual Threads**: Uses Java 21's Virtual Threads (Project Loom) for lightweight concurrency
- **Parallel Processing**: Processes multiple records in parallel using CompletableFuture
- **Automatic Retry**: Configurable retry mechanism with exponential backoff
- **Comprehensive Logging**: All processing attempts logged to database
- **Failure Tracking**: Failed records are logged with full error details
- **REST API**: Endpoints to trigger processing and monitor status

## Architecture

```
┌──────────────┐
│  PostgreSQL  │
│ (JSON CLOB)  │
└──────┬───────┘
       │
       ▼
┌──────────────────────┐
│ LocalEtlOrchestrator │ ←─── Scheduled/Manual Trigger
│  (Virtual Threads)   │
└──────────┬───────────┘
           │
           ├─▶ Record 1 ──▶ [Transform] ──▶ [Write CSV] ──▶ [Success/Retry]
           ├─▶ Record 2 ──▶ [Transform] ──▶ [Write CSV] ──▶ [Success/Retry]
           ├─▶ Record 3 ──▶ [Transform] ──▶ [Write CSV] ──▶ [Success/Retry]
           └─▶ Record N ──▶ [Transform] ──▶ [Write CSV] ──▶ [Success/Retry]
                                                 │
                                                 ▼
                                        ┌────────────────┐
                                        │ Processing Log │
                                        │   (Database)   │
                                        └────────────────┘
```

## Prerequisites

- Java 17+ (Java 21+ recommended for Virtual Threads)
- PostgreSQL 12+
- Maven 3.9+

## Quick Start

### 1. Start PostgreSQL

```bash
# Using Docker
docker run -d \
  --name etl-postgres \
  -e POSTGRES_DB=etldb \
  -e POSTGRES_USER=etluser \
  -e POSTGRES_PASSWORD=etlpass \
  -p 5432:5432 \
  postgres:16-alpine

# Initialize database
psql -h localhost -U etluser -d etldb -f init-db.sql
psql -h localhost -U etluser -d etldb -f src/main/resources/schema-postgresql.sql
```

### 2. Run Application in Local Mode

```bash
# Build
mvn clean package

# Run with local profile
java -jar target/json-to-csv-etl-1.0.0.jar --spring.profiles.active=local

# Or using Maven
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

### 3. Verify It's Running

```bash
# Health check
curl http://localhost:8080/api/local-etl/health

# Get statistics
curl http://localhost:8080/api/local-etl/stats
```

## Configuration

Edit `application-local.yml`:

```yaml
app:
  etl:
    batch-size: 100           # Records processed per batch
    max-retries: 3            # Maximum retry attempts
    scheduling:
      enabled: true           # Enable automatic scheduling
      cron: "0 */5 * * * ?"   # Run every 5 minutes
```

### Environment Variables

| Variable | Description | Default |
|----------|-------------|---------|
| `DB_URL` | Database URL | `jdbc:postgresql://localhost:5432/etldb` |
| `DB_USERNAME` | Database username | `etluser` |
| `DB_PASSWORD` | Database password | `etlpass` |
| `ETL_BATCH_SIZE` | Records per batch | `100` |
| `MAX_RETRIES` | Retry attempts | `3` |
| `OUTPUT_DIRECTORY` | CSV output path | `./output` |
| `SCHEDULING_ENABLED` | Enable scheduler | `true` |

## API Endpoints

### Trigger Processing

```bash
POST /api/local-etl/process
```

Example:
```bash
curl -X POST http://localhost:8080/api/local-etl/process
```

Response:
```json
{
  "status": "STARTED",
  "message": "ETL processing has been triggered"
}
```

### Get Statistics

```bash
GET /api/local-etl/stats
```

Example:
```bash
curl http://localhost:8080/api/local-etl/stats
```

Response:
```json
{
  "totalRecords": 1000,
  "processedRecords": 950,
  "failedRecords": 10,
  "recentFailures24h": 5,
  "pendingRecords": 50
}
```

### Get Record Processing Logs

```bash
GET /api/local-etl/logs/record/{recordId}
```

Example:
```bash
curl http://localhost:8080/api/local-etl/logs/record/123
```

Response:
```json
[
  {
    "id": 1,
    "recordId": 123,
    "recordKey": "REC-001",
    "status": "SUCCESS",
    "stage": "COMPLETION",
    "attemptNumber": 1,
    "processingTimeMs": 1250,
    "createdAt": "2024-11-17T10:30:00"
  },
  {
    "id": 2,
    "recordId": 123,
    "recordKey": "REC-001",
    "status": "STARTED",
    "stage": "EXTRACTION",
    "attemptNumber": 1,
    "createdAt": "2024-11-17T10:29:58"
  }
]
```

### Get Recent Failures

```bash
GET /api/local-etl/logs/failures?hours=24
```

Example:
```bash
curl http://localhost:8080/api/local-etl/logs/failures?hours=48
```

### Get All Failed Records

```bash
GET /api/local-etl/logs/failed
```

## How It Works

### 1. Parallel Processing with Virtual Threads

The service uses Java's Virtual Threads for lightweight concurrency:

```java
@Async("virtualThreadExecutor")
public CompletableFuture<Boolean> processRecordAsync(DataRecord record) {
    // Process record in parallel
}
```

Benefits:
- Thousands of concurrent virtual threads (vs. hundreds with platform threads)
- Lower memory overhead
- Better resource utilization
- Ideal for I/O-bound tasks (database, file writes)

### 2. Retry Mechanism

Automatic retry with exponential backoff:

```java
@Retryable(
    maxAttempts = 3,
    backoff = @Backoff(delay = 1000, multiplier = 2, maxDelay = 10000)
)
```

Retry schedule:
- Attempt 1: Immediate
- Attempt 2: After 1 second
- Attempt 3: After 2 seconds

### 3. Processing Stages

Each record goes through stages:

1. **EXTRACTION**: Fetch from database
2. **TRANSFORMATION**: JSON → CSV conversion
3. **FILE_WRITING**: Write CSV files to disk
4. **COMPLETION**: Mark as processed

Each stage is logged to the database.

### 4. Failure Handling

When a record fails:
1. Error message and stack trace are logged
2. Record is retried (up to max retries)
3. After max retries, marked as FAILED
4. Can be manually reprocessed later

## Monitoring

### Database Queries

Check processing status:

```sql
-- Count by status
SELECT status, COUNT(*)
FROM processing_logs
GROUP BY status;

-- Recent failures
SELECT *
FROM processing_logs
WHERE status = 'FAILED'
  AND created_at > NOW() - INTERVAL '24 hours'
ORDER BY created_at DESC;

-- Processing time statistics
SELECT
    AVG(processing_time_ms) as avg_time,
    MAX(processing_time_ms) as max_time,
    MIN(processing_time_ms) as min_time
FROM processing_logs
WHERE status = 'SUCCESS'
  AND stage = 'COMPLETION';

-- Retry analysis
SELECT
    attempt_number,
    COUNT(*) as count
FROM processing_logs
WHERE status = 'RETRYING'
GROUP BY attempt_number
ORDER BY attempt_number;
```

### Application Metrics

Access Prometheus metrics:
```bash
curl http://localhost:8080/actuator/prometheus
```

View metrics in browser:
```bash
open http://localhost:8080/actuator/metrics
```

## Testing

### Insert Test Data

```sql
INSERT INTO data_records (record_key, json_data, processed, created_at, updated_at)
VALUES (
    'TEST-001',
    '{"id": 1, "name": "Test", "value": 100}',
    FALSE,
    NOW(),
    NOW()
);
```

### Trigger Processing

```bash
curl -X POST http://localhost:8080/api/local-etl/process
```

### Check Results

```bash
# Check if processed
curl http://localhost:8080/api/local-etl/logs/record/1

# Check output files
ls -la ./output/TEST-001/
```

## Comparison: Local vs Kafka Mode

| Feature | Local Mode | Kafka Mode |
|---------|------------|------------|
| **Concurrency** | Virtual Threads | Multiple Consumers |
| **Scalability** | Single instance | Multi-instance |
| **Complexity** | Low | Medium |
| **Dependencies** | PostgreSQL only | PostgreSQL + Kafka |
| **Retry** | Built-in | Manual/DLQ |
| **Monitoring** | Database logs | Kafka metrics |
| **Best For** | Development, Small scale | Production, Large scale |

## Performance Tuning

### Adjust Batch Size

Larger batches = more parallelism but higher memory:

```yaml
app:
  etl:
    batch-size: 500  # Process 500 records in parallel
```

### Database Connection Pool

For high concurrency:

```yaml
spring:
  datasource:
    hikari:
      maximum-pool-size: 50   # Increase for more parallel threads
      minimum-idle: 20
```

### Retry Configuration

Customize retry behavior in `LocalEtlOrchestrator.java`:

```java
@Retryable(
    maxAttempts = 5,  // More retries
    backoff = @Backoff(
        delay = 2000,      // Initial delay
        multiplier = 1.5,  // Backoff multiplier
        maxDelay = 30000   // Max delay
    )
)
```

## Troubleshooting

### Issue: Too many database connections

**Solution**: Reduce batch size or connection pool size

```yaml
app:
  etl:
    batch-size: 50

spring:
  datasource:
    hikari:
      maximum-pool-size: 20
```

### Issue: OutOfMemoryError

**Solution**: Reduce batch size or increase JVM memory

```bash
java -Xmx4g -jar target/json-to-csv-etl-1.0.0.jar --spring.profiles.active=local
```

### Issue: Slow processing

**Solution**: Check processing logs for bottlenecks

```sql
SELECT
    stage,
    AVG(processing_time_ms) as avg_time
FROM processing_logs
WHERE status = 'SUCCESS'
GROUP BY stage;
```

### Issue: Records stuck in RETRYING

**Solution**: Check for persistent errors, increase max retries

```sql
-- Find stuck records
SELECT DISTINCT record_id, record_key
FROM processing_logs
WHERE status = 'RETRYING'
  AND created_at < NOW() - INTERVAL '1 hour';
```

## Migration from Kafka Mode

To switch from Kafka to local mode:

1. Change profile: `--spring.profiles.active=local`
2. Remove Kafka dependencies from docker-compose
3. Use LocalEtlController instead of EtlController

Both modes can coexist using Spring profiles!

## Advanced: Custom Processing Logic

Extend the orchestrator for custom logic:

```java
@Service
@Profile("local")
public class CustomEtlOrchestrator extends LocalEtlOrchestrator {

    @Override
    protected boolean processRecordWithRetry(DataRecord record, int attemptNumber) {
        // Custom preprocessing
        validateRecord(record);

        // Call parent implementation
        boolean success = super.processRecordWithRetry(record, attemptNumber);

        // Custom postprocessing
        if (success) {
            notifyExternalSystem(record);
        }

        return success;
    }
}
```

## Production Deployment

For production use of local mode:

1. **Enable health checks**:
   ```yaml
   management:
     endpoint:
       health:
         probes:
           enabled: true
   ```

2. **Configure logging**:
   ```yaml
   logging:
     file:
       name: /var/log/etl/application.log
       max-size: 100MB
   ```

3. **Set resource limits**:
   ```bash
   docker run \
     --memory=4g \
     --cpus=4 \
     -e SPRING_PROFILES_ACTIVE=local \
     json-to-csv-etl:1.0.0
   ```

4. **Monitor metrics**:
   - Use Prometheus/Grafana
   - Set up alerts on failure rates
   - Monitor processing time trends

## Summary

Local mode provides:
- ✅ Simple setup (no Kafka)
- ✅ Parallel processing (Virtual Threads)
- ✅ Automatic retry (configurable)
- ✅ Comprehensive logging (database)
- ✅ Production ready (with monitoring)

Perfect for:
- Local development
- Small to medium workloads
- Simplified deployment
- Learning and testing
