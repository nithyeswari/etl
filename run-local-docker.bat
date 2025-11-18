@echo off
setlocal enabledelayedexpansion
REM Quick start script for local mode using Docker for building

echo ╔════════════════════════════════════════════════════════════════╗
echo ║   JSON to CSV ETL - Local Mode (Docker Build) - Windows       ║
echo ╚════════════════════════════════════════════════════════════════╝
echo.
echo This script uses Docker to build the application (no Maven needed)
echo.

REM Check if PostgreSQL Docker container is running
echo Step 1: Checking PostgreSQL...
docker ps | findstr etl-postgres-local >nul 2>&1
if errorlevel 1 (
    echo Starting PostgreSQL with Docker...
    docker run -d --name etl-postgres-local -e POSTGRES_DB=etldb -e POSTGRES_USER=etluser -e POSTGRES_PASSWORD=etlpass -p 5432:5432 postgres:16-alpine
    echo ✓ PostgreSQL started
    echo   Waiting for PostgreSQL to be ready...
    timeout /t 10 /nobreak >nul
) else (
    echo ✓ PostgreSQL is already running
)

REM Initialize database
echo.
echo Step 2: Initializing database...
echo   Creating tables...
docker exec -i etl-postgres-local psql -U etluser -d etldb < init-db.sql 2>nul
docker exec -i etl-postgres-local psql -U etluser -d etldb < src\main\resources\schema-postgresql.sql 2>nul
echo ✓ Database initialized

REM Build application using Docker
echo.
echo Step 3: Building application using Docker (Maven inside container)...
echo   This may take a few minutes on first build...

docker build -t json-to-csv-etl:local -f Dockerfile .
if errorlevel 1 (
    echo ✗ Build failed
    pause
    exit /b 1
)
echo ✓ Application built

REM Create output directory
echo.
echo Step 4: Creating output directory...
if not exist "output" mkdir output
echo ✓ Output directory created: .\output

REM Run application in Docker
echo.
echo Step 5: Running application in local mode...
echo ════════════════════════════════════════════════════════════════
echo.
echo Application running in Docker container
echo Press Ctrl+C to stop
echo.

REM Run the application container
docker run --rm ^
  --name etl-app-local ^
  --network bridge ^
  -p 8080:8080 ^
  -e SPRING_PROFILES_ACTIVE=local ^
  -e DB_URL=jdbc:postgresql://host.docker.internal:5432/etldb ^
  -e DB_USERNAME=etluser ^
  -e DB_PASSWORD=etlpass ^
  -e OUTPUT_DIRECTORY=/app/output ^
  -e SCHEDULING_ENABLED=true ^
  -v "%CD%\output:/app/output" ^
  json-to-csv-etl:local

echo.
echo ════════════════════════════════════════════════════════════════
echo Application stopped
pause
