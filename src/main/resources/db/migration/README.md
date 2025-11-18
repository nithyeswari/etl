# Database Migrations

This directory contains database migration scripts for the ETL application.

## Migration Tool

We recommend using **Flyway** or **Liquibase** for managing migrations.

### Using Flyway

Add to `pom.xml`:
```xml
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-core</artifactId>
</dependency>
```

Add to `application.yml`:
```yaml
spring:
  flyway:
    enabled: true
    locations: classpath:db/migration
    baseline-on-migrate: true
```

### Manual Execution

If not using a migration tool, execute scripts manually:

```bash
# Connect to database
psql -U postgres -d etl_db

# Execute migrations in order
\i V1_0__initial_schema.sql
\i V1_1__optimize_for_jdbc.sql
```

## Migration Files

### V1_0__initial_schema.sql
- Creates initial `data_records` table
- Creates basic indexes
- Creates optional `processing_log` table
- Compatible with both JPA and JDBC architectures

### V1_1__optimize_for_jdbc.sql
- Optimizes indexes for JDBC streaming
- Adds partial indexes for better performance
- Creates ETL execution audit log
- Updates table statistics

## Schema Overview

### data_records
Main table containing JSON data to be processed.

| Column | Type | Description |
|--------|------|-------------|
| id | BIGSERIAL | Primary key |
| record_key | VARCHAR(255) | Unique identifier |
| json_data | TEXT | JSON payload |
| processed | BOOLEAN | Processing flag |
| created_at | TIMESTAMP | Creation timestamp |
| processed_at | TIMESTAMP | Processing timestamp |

### etl_execution_log
Audit log for ETL pipeline runs (optional).

| Column | Type | Description |
|--------|------|-------------|
| id | BIGSERIAL | Primary key |
| table_name | VARCHAR(255) | Source table |
| records_processed | BIGINT | Success count |
| records_failed | BIGINT | Failure count |
| duration_ms | BIGINT | Execution time |
| started_at | TIMESTAMP | Start time |
| completed_at | TIMESTAMP | End time |

## Performance Tips

1. **Partial Indexes**: Used for frequently queried subsets (unprocessed records)
2. **Statistics**: Increased statistics target for better query planning
3. **Analyze**: Run ANALYZE after bulk inserts
4. **Vacuum**: Schedule regular VACUUM for large tables

```sql
-- Manual maintenance
VACUUM ANALYZE data_records;

-- Check index usage
SELECT schemaname, tablename, indexname, idx_scan
FROM pg_stat_user_indexes
WHERE tablename = 'data_records'
ORDER BY idx_scan DESC;
```

## Rollback

To rollback migrations:

```sql
-- Rollback V1_1
DROP INDEX IF EXISTS idx_data_records_unprocessed;
DROP TABLE IF EXISTS etl_execution_log;
-- Restore old index
CREATE INDEX idx_data_records_processed ON data_records(processed);

-- Full rollback to clean state
DROP TABLE IF EXISTS data_records CASCADE;
DROP TABLE IF EXISTS processing_log CASCADE;
DROP TABLE IF EXISTS etl_execution_log CASCADE;
```

## Testing Migrations

```bash
# Test in Docker
docker run --name postgres-test -e POSTGRES_PASSWORD=postgres -d postgres:16
docker exec -i postgres-test psql -U postgres < V1_0__initial_schema.sql
docker exec -i postgres-test psql -U postgres < V1_1__optimize_for_jdbc.sql

# Verify
docker exec -it postgres-test psql -U postgres -c "\dt"
docker exec -it postgres-test psql -U postgres -c "\di"
```
