@echo off
echo ╔════════════════════════════════════════════════════════════════╗
echo ║        JSON to CSV ETL - Local Mode (Docker Compose)          ║
echo ╚════════════════════════════════════════════════════════════════╝
echo.
echo Cleaning up old containers...
docker-compose -f docker-compose-local.yml down 2>nul
docker stop etl-postgres-local 2>nul
docker rm etl-postgres-local 2>nul

echo.
echo Starting application in LOCAL mode (no Kafka required)...
echo.

docker-compose -f docker-compose-local.yml build --no-cache
docker-compose -f docker-compose-local.yml up

echo.
echo Application stopped
pause
