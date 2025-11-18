# CSV vs DuckDB Loading Strategies

## Architecture Comparison

### 1. CSV Intermediate Approach (Current Default)

```
JSON → Transform → CSV Files → (Manual) DuckDB Load
```

**Pros:**
- **Portability**: CSVs work with any tool (DuckDB, Snowflake, BigQuery, Excel)
- **Auditable**: Human-readable, easy to inspect and debug
- **Flexible**: Can reload/reprocess without re-extracting from source
- **Versioned**: Keep historical snapshots of extracted data
- **Fault Tolerant**: If DuckDB load fails, CSVs remain intact
- **Schema Discovery**: See exact structure before committing to database
- **Compliance**: Meet data retention requirements with raw files

**Cons:**
- Extra storage required (CSV + database)
- Two-step process (generate CSV, then load)
- Higher latency to queryable data
- Manual DuckDB loading step (unless automated)

**Best For:**
- Data lakes / archival requirements
- Multiple downstream consumers
- Regulated industries (audit trails)
- Large batch processing
- Development/debugging scenarios

---

### 2. Direct DuckDB Approach (DuckDbSinkAdapter)

```
JSON → Transform → DuckDB (direct insert)
```

**Pros:**
- **Immediate Queryability**: Data instantly available for analytics
- **Lower Latency**: One-step process, faster end-to-end
- **Less Storage**: No intermediate CSV files
- **Atomic Transactions**: All-or-nothing writes
- **Automatic Compression**: DuckDB's native format more efficient
- **Simpler Pipeline**: Fewer moving parts

**Cons:**
- Vendor lock-in (DuckDB-specific)
- Harder to audit raw data
- Schema changes require migrations
- Can't easily replay/reprocess
- No portable intermediate format

**Best For:**
- Real-time analytics dashboards
- Development/testing environments
- Small to medium datasets
- When immediate querying is priority
- Single consumer (DuckDB only)

---

### 3. Hybrid Approach (HybridCsvDuckDbSinkAdapter)

```
JSON → Transform → CSV Files (archive)
                 ↘ DuckDB (analytics)
```

**Pros:**
- **Best of Both Worlds**: Archive + immediate analytics
- **Fault Isolation**: If DuckDB fails, CSVs preserved
- **Compliance + Performance**: Meet audit requirements while enabling fast queries
- **Flexible Recovery**: Rebuild DuckDB from CSVs if needed
- **Multiple Consumers**: CSVs for Snowflake, DuckDB for dashboards

**Cons:**
- Highest resource usage (CPU, storage, memory)
- More complex configuration
- Potential for CSV/DuckDB drift if not careful
- Slowest writes (two sinks)

**Best For:**
- Production data warehouses
- Enterprise ETL pipelines
- When both compliance AND performance matter
- Multi-team organizations (different consumers)

---

## Performance Benchmarks (Typical)

| Metric | CSV Only | DuckDB Only | Hybrid |
|--------|----------|-------------|--------|
| Write Throughput | ~100K rows/s | ~150K rows/s | ~80K rows/s |
| Storage (1M rows) | 200MB CSV | 50MB DuckDB | 250MB total |
| Time to Queryable | Minutes-Hours* | Seconds | Seconds |
| Recovery Time | Fast (CSVs ready) | Medium (rerun) | Fast (CSVs ready) |

*Depends on manual DuckDB load step

---

## Configuration Examples

### Use DuckDB Direct

```yaml
spring:
  profiles:
    active: processor

etl:
  sink:
    type: duckdb  # Instead of filesystem
    duckdb:
      database-path: /data/analytics.duckdb
      threads: 8
      memory-limit: 4GB
      create-indexes: true
      index-columns:
        - _id
        - created_at
```

### Use Hybrid Approach

```yaml
etl:
  sink:
    type: hybrid
    csv:
      base-path: /data/archive
      compression-enabled: true
    duckdb:
      database-path: /data/analytics.duckdb
```

### Load CSVs into DuckDB Later

```sql
-- After CSV generation, bulk load into DuckDB
CREATE TABLE orders AS 
  SELECT * FROM read_csv_auto('/data/archive/order_*.csv');

CREATE TABLE order_items AS 
  SELECT * FROM read_csv_auto('/data/archive/order_items_*.csv');

-- Create indexes for performance
CREATE INDEX idx_orders_id ON orders(_id);
CREATE INDEX idx_items_parent ON order_items(_parent_id);
```

---

## Decision Matrix

**Choose CSV Intermediate if:**
- ✅ You need portable data format
- ✅ Multiple tools will consume the data
- ✅ Audit/compliance requirements exist
- ✅ You want to archive raw extracted data
- ✅ Schema may evolve frequently

**Choose DuckDB Direct if:**
- ✅ Immediate analytics is critical
- ✅ DuckDB is your only consumer
- ✅ Storage space is limited
- ✅ You want simplest pipeline
- ✅ Development/testing environment

**Choose Hybrid if:**
- ✅ You have resources for both
- ✅ Enterprise production requirements
- ✅ Need compliance AND performance
- ✅ Multiple teams with different needs
- ✅ Want disaster recovery options

---

## Migration Path

Start with **CSV → DuckDB manual load**, then graduate to direct or hybrid:

1. **Phase 1**: CSV generation (what you have)
2. **Phase 2**: Automated DuckDB loading from CSVs
3. **Phase 3**: Direct DuckDB writes (remove CSV if not needed)
4. **Phase 4**: Hybrid (add CSV back if compliance requires)

This lets you learn DuckDB without big architectural changes.

---

## Code Examples

### Direct DuckDB Usage

```java
// In Spring configuration
@Bean
@Profile("processor-duckdb")
public SinkPort duckDbSink(AdapterFactory factory) {
    return factory.createDuckDbSink("/data/warehouse.duckdb");
}
```

### Hybrid Usage

```java
@Bean
@Profile("processor-hybrid")
public SinkPort hybridSink(AdapterFactory factory) {
    var csvConfig = FileSystemCsvSinkAdapter.FileSystemSinkConfiguration
            .defaults("/data/archive");
    
    var duckDbConfig = DuckDbSinkAdapter.DuckDbSinkConfiguration
            .defaults("/data/analytics.duckdb");
    
    return factory.createHybridSink(csvConfig, duckDbConfig);
}
```

### Query DuckDB After Processing

```java
DuckDbSinkAdapter duckDb = (DuckDbSinkAdapter) sinkPort;

// Run analytics query
ResultSet rs = duckDb.executeQuery(
    "SELECT customer_name, SUM(total_amount) " +
    "FROM orders GROUP BY customer_name"
);

// Export to Parquet for long-term storage
duckDb.exportToParquet("orders", "/data/parquet/orders.parquet");
```

---

## Recommendation

For your use case, I'd suggest:

**Start**: CSV generation (current implementation)  
**Next**: Add automated DuckDB loading from CSVs as separate job  
**Future**: Evaluate direct DuckDB or hybrid based on requirements

This gives you time to learn DuckDB's behavior without rearchitecting, while keeping portability.