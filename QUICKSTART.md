# Quick Start Guide

Get the JSON to CSV ETL service running in minutes!

## Choose Your Mode

### Option 1: Local Mode (Recommended for Development)
**No Kafka required** - Uses Virtual Threads for parallel processing

### Option 2: Production Mode
**Full Kafka pipeline** - Scalable event-driven architecture

---

## 🚀 Local Mode Quick Start

### Windows

```cmd
# Run the quick start script
run-local.bat
```

### Linux/Mac

```bash
# Make script executable
chmod +x run-local.sh

# Run the quick start script
./run-local.sh
```

### Manual Steps

1. **Start PostgreSQL**
   ```bash
   docker run -d --name etl-postgres-local \
     -e POSTGRES_DB=etldb \
     -e POSTGRES_USER=etluser \
     -e POSTGRES_PASSWORD=etlpass \
     -p 5432:5432 \
     postgres:16-alpine
   ```

2. **Initialize Database**
   ```bash
   export PGPASSWORD=etlpass
   psql -h localhost -U etluser -d etldb -f init-db.sql
   psql -h localhost -U etluser -d etldb -f src/main/resources/schema-postgresql.sql
   ```

3. **Build & Run**
   ```bash
   mvn clean package -DskipTests
   java -jar target/json-to-csv-etl-1.0.0.jar --spring.profiles.active=local
   ```

4. **Test It**
   ```bash
   # Check health
   curl http://localhost:8080/api/local-etl/health

   # Trigger processing
   curl -X POST http://localhost:8080/api/local-etl/process

   # View stats
   curl http://localhost:8080/api/local-etl/stats
   ```

---

## 🏭 Production Mode Quick Start

### Start All Services

```bash
# Start everything with Docker Compose
docker-compose up -d

# Check status
docker-compose ps

# View logs
docker-compose logs -f etl-app
```

### Access Services

- **Application**: http://localhost:8080
- **Kafka UI**: http://localhost:8090
- **Prometheus**: http://localhost:9090
- **Grafana**: http://localhost:3000 (admin/admin)

### Test It

```bash
# Trigger ETL
curl -X POST http://localhost:8080/api/etl/extract

# Check health
curl http://localhost:8080/actuator/health

# View metrics
curl http://localhost:8080/actuator/prometheus
```

---

## 📊 Complete Demo with Complex JSON

### Run the Full Demo

```bash
# Make scripts executable (Linux/Mac)
chmod +x scripts/*.sh

# Run complete demonstration
bash scripts/run-complete-demo.sh
```

This will:
1. Start all services
2. Insert complex nested JSON data
3. Process it through the ETL pipeline
4. Generate multiple CSV files
5. Load data into DuckDB
6. Run analytical queries

---

## 💾 Test Data Examples

### Simple Example

```sql
INSERT INTO data_records (record_key, json_data, processed, created_at, updated_at)
VALUES (
    'SIMPLE-001',
    '{"id": 1, "name": "John Doe", "age": 30, "email": "john@example.com"}',
    FALSE,
    NOW(),
    NOW()
);
```

### Complex Nested Example

```sql
INSERT INTO data_records (record_key, json_data, processed, created_at, updated_at)
VALUES (
    'COMPLEX-001',
    '{
        "customerId": "CUST-001",
        "name": "ACME Corp",
        "address": {
            "street": "123 Main St",
            "city": "New York"
        },
        "orders": [
            {
                "orderId": "ORD-001",
                "amount": 1500,
                "items": [
                    {"productId": "P1", "quantity": 2},
                    {"productId": "P2", "quantity": 5}
                ]
            }
        ]
    }',
    FALSE,
    NOW(),
    NOW()
);
```

---

## 📁 Output Structure

After processing, find your CSV files:

```
output/
└── RECORD-KEY/
    ├── main.csv                     # Main table
    ├── main_address.csv             # Nested object
    ├── main_orders.csv              # Array of objects
    ├── main_orders_items.csv        # Nested array
    ├── _metadata.json               # Table relationships
    └── load_duckdb.sql              # DuckDB import script
```

---

## 🦆 Load into DuckDB

### Method 1: Use Generated Script

```bash
cd output/RECORD-KEY/
duckdb mydata.db < load_duckdb.sql
```

### Method 2: Manual Import

```sql
duckdb mydata.db

-- Import tables
CREATE TABLE main AS SELECT * FROM read_csv_auto('main.csv');
CREATE TABLE orders AS SELECT * FROM read_csv_auto('main_orders.csv');

-- Query data
SELECT * FROM main;

-- Join tables
SELECT m.name, o.orderId, o.amount
FROM main m
JOIN orders o ON m.id = o.parent_id;
```

---

## 🔍 Monitoring

### Local Mode

```bash
# Get statistics
curl http://localhost:8080/api/local-etl/stats

# View processing logs
curl http://localhost:8080/api/local-etl/logs/record/1

# Get recent failures
curl http://localhost:8080/api/local-etl/logs/failures?hours=24
```

### Production Mode

```bash
# Health check
curl http://localhost:8080/actuator/health

# Prometheus metrics
curl http://localhost:8080/actuator/prometheus

# Kafka UI
open http://localhost:8090
```

---

## 📖 Documentation

- **Full README**: [README.md](README.md)
- **Local Mode Guide**: [LOCAL_MODE_README.md](LOCAL_MODE_README.md)
- **Deployment Guide**: [DEPLOYMENT.md](DEPLOYMENT.md)

---

## 🛠️ Common Commands

### Local Mode

```bash
# Start application
java -jar target/json-to-csv-etl-1.0.0.jar --spring.profiles.active=local

# Trigger processing
curl -X POST http://localhost:8080/api/local-etl/process

# View stats
curl http://localhost:8080/api/local-etl/stats
```

### Production Mode

```bash
# Start services
docker-compose up -d

# Scale application
docker-compose up -d --scale etl-app=3

# View logs
docker-compose logs -f etl-app

# Stop services
docker-compose down
```

### Development

```bash
# Build
mvn clean package

# Run tests
mvn test

# Run with specific profile
mvn spring-boot:run -Dspring-boot.run.profiles=local

# Build Docker image
docker build -t json-to-csv-etl:1.0.0 .
```

---

## ❓ Troubleshooting

### PostgreSQL Connection Failed

```bash
# Check if PostgreSQL is running
docker ps | grep postgres

# Restart PostgreSQL
docker restart etl-postgres-local
```

### Port Already in Use

```bash
# Find what's using port 8080
lsof -i :8080    # Mac/Linux
netstat -ano | findstr :8080    # Windows

# Kill process or change port
export SERVER_PORT=8081
```

### No CSV Files Generated

```bash
# Check logs
docker-compose logs etl-app

# Verify output directory
ls -la ./output

# Check processing status
curl http://localhost:8080/api/local-etl/stats
```

---

## 🎯 Next Steps

1. **Read the docs**: Check [README.md](README.md) for detailed information
2. **Try examples**: Run the demo scripts in `scripts/`
3. **Customize**: Modify `application-local.yml` for your needs
4. **Deploy**: Follow [DEPLOYMENT.md](DEPLOYMENT.md) for production

---

## 🆘 Getting Help

- Check application logs
- Review processing logs in database
- Run health checks
- Consult the full documentation

**Happy ETL-ing! 🚀**
