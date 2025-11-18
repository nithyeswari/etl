@echo off
echo ╔════════════════════════════════════════════════════════════════╗
echo ║                View Generated CSV Files                        ║
echo ╚════════════════════════════════════════════════════════════════╝
echo.

echo Available output directories:
docker exec etl-app-local ls /app/output/
echo.

set /p RECORD_KEY="Enter record key to view (e.g., SAMPLE-001): "

echo.
echo Files for %RECORD_KEY%:
echo ────────────────────────────────────────────────────────────────
docker exec etl-app-local ls -lh /app/output/%RECORD_KEY%/
echo.

echo.
echo Preview of main.csv:
echo ────────────────────────────────────────────────────────────────
docker exec etl-app-local head -10 /app/output/%RECORD_KEY%/main.csv
echo.

echo.
echo Metadata:
echo ────────────────────────────────────────────────────────────────
docker exec etl-app-local cat /app/output/%RECORD_KEY%/_metadata.json
echo.

echo.
echo DuckDB Load Script:
echo ────────────────────────────────────────────────────────────────
docker exec etl-app-local cat /app/output/%RECORD_KEY%/load_duckdb.sql
echo.

pause
