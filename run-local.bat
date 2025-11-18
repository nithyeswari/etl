@echo off
setlocal enabledelayedexpansion
REM Quick start script for local mode on Windows

echo ╔════════════════════════════════════════════════════════════════╗
echo ║      JSON to CSV ETL - Local Mode Quick Start (Windows)       ║
echo ╚════════════════════════════════════════════════════════════════╝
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

REM Build application
echo.
echo Step 3: Building application...
if not exist "target\json-to-csv-etl-1.0.0.jar" (
    echo   Building with Maven...
    call mvn clean package -DskipTests
    if errorlevel 1 (
        echo ✗ Build failed
        pause
        exit /b 1
    )
    echo ✓ Application built
) else (
    echo ✓ Application already built (use 'mvn clean package' to rebuild)
)

REM Create output directory
echo.
echo Step 4: Creating output directory...
if not exist "output" mkdir output
echo ✓ Output directory created: .\output

REM Start application
echo.
echo Step 5: Starting application in local mode...
echo ════════════════════════════════════════════════════════════════
echo.
echo Press Ctrl+C to stop the application
echo.

REM Set environment variables
set DB_URL=jdbc:postgresql://localhost:5432/etldb
set DB_USERNAME=etluser
set DB_PASSWORD=etlpass
set OUTPUT_DIRECTORY=.\output
set SPRING_PROFILES_ACTIVE=local

REM Run application
java -jar target\json-to-csv-etl-1.0.0.jar --spring.profiles.active=local --logging.level.com.etl=DEBUG

echo.
echo ════════════════════════════════════════════════════════════════
echo Application stopped
pause
