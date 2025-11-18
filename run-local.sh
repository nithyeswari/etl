#!/bin/bash

# Quick start script for local mode (no Kafka)

echo "╔════════════════════════════════════════════════════════════════╗"
echo "║      JSON to CSV ETL - Local Mode Quick Start                 ║"
echo "╚════════════════════════════════════════════════════════════════╝"
echo ""

# Check if PostgreSQL is running
echo "Step 1: Checking PostgreSQL..."
if ! command -v psql &> /dev/null; then
    echo "⚠️  psql not found. Starting PostgreSQL with Docker..."

    docker run -d \
      --name etl-postgres-local \
      -e POSTGRES_DB=etldb \
      -e POSTGRES_USER=etluser \
      -e POSTGRES_PASSWORD=etlpass \
      -p 5432:5432 \
      postgres:16-alpine

    echo "✓ PostgreSQL started"
    echo "  Waiting for PostgreSQL to be ready..."
    sleep 10
else
    echo "✓ PostgreSQL available"
fi

# Initialize database
echo ""
echo "Step 2: Initializing database..."
export PGPASSWORD=etlpass

# Check if tables exist
TABLE_EXISTS=$(psql -h localhost -U etluser -d etldb -tAc "SELECT COUNT(*) FROM information_schema.tables WHERE table_name='data_records';" 2>/dev/null || echo "0")

if [ "$TABLE_EXISTS" = "0" ]; then
    echo "  Creating tables..."
    psql -h localhost -U etluser -d etldb -f init-db.sql
    psql -h localhost -U etluser -d etldb -f src/main/resources/schema-postgresql.sql
    echo "✓ Database initialized"
else
    echo "✓ Database already initialized"
fi

# Build application
echo ""
echo "Step 3: Building application..."
if [ ! -f "target/json-to-csv-etl-1.0.0.jar" ]; then
    mvn clean package -DskipTests
    echo "✓ Application built"
else
    echo "✓ Application already built (use 'mvn clean package' to rebuild)"
fi

# Create output directory
echo ""
echo "Step 4: Creating output directory..."
mkdir -p ./output
echo "✓ Output directory created: ./output"

# Start application
echo ""
echo "Step 5: Starting application in local mode..."
echo "════════════════════════════════════════════════════════════════"
echo ""

# Set environment variables
export DB_URL=jdbc:postgresql://localhost:5432/etldb
export DB_USERNAME=etluser
export DB_PASSWORD=etlpass
export OUTPUT_DIRECTORY=./output
export SPRING_PROFILES_ACTIVE=local

# Run application
java -jar target/json-to-csv-etl-1.0.0.jar \
  --spring.profiles.active=local \
  --logging.level.com.etl=DEBUG

echo ""
echo "════════════════════════════════════════════════════════════════"
echo "Application stopped"
