#!/bin/bash

# Complete demonstration script

echo "╔════════════════════════════════════════════════════════════════╗"
echo "║    JSON to CSV ETL - Complete Demonstration                   ║"
echo "╚════════════════════════════════════════════════════════════════╝"
echo ""

# Start services
echo "Step 1: Starting all services..."
docker-compose up -d

echo "Waiting for services to be healthy..."
sleep 30

# Check health
echo ""
echo "Step 2: Checking service health..."
echo "- Application: $(curl -s http://localhost:8080/actuator/health | grep -o '"status":"[^"]*"')"
echo "- Kafka UI: http://localhost:8090"
echo "- Prometheus: http://localhost:9090"
echo "- Grafana: http://localhost:3000"
echo ""

# Run the complex JSON test
echo "Step 3: Testing complex JSON conversion..."
bash scripts/test-complex-json.sh

echo ""
echo "Step 4: Loading data into DuckDB and running queries..."
bash scripts/load-duckdb-demo.sh

echo ""
echo "╔════════════════════════════════════════════════════════════════╗"
echo "║                    Demonstration Complete!                     ║"
echo "╚════════════════════════════════════════════════════════════════╝"
echo ""
echo "Summary of what was demonstrated:"
echo "1. ✓ Complex nested JSON structure"
echo "2. ✓ Automatic flattening to multiple CSV files"
echo "3. ✓ Preservation of relationships via parent_id"
echo "4. ✓ DuckDB loading and querying"
echo "5. ✓ Advanced analytics on flattened data"
echo ""
echo "Generated Files:"
docker-compose exec etl-app find /app/output/COMPLEX-TEST-001 -type f -name "*.csv" -o -name "*.json" -o -name "*.sql"
echo ""
echo "Access the application:"
echo "- Trigger ETL: curl -X POST http://localhost:8080/api/etl/extract"
echo "- View metrics: http://localhost:8080/actuator/prometheus"
echo "- Kafka UI: http://localhost:8090"
echo ""
