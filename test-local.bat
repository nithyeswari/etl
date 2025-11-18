@echo off
echo ╔════════════════════════════════════════════════════════════════╗
echo ║              Testing Local ETL Application                     ║
echo ╚════════════════════════════════════════════════════════════════╝
echo.

echo Waiting for application to be ready...
timeout /t 5 /nobreak >nul

echo.
echo Test 1: Health Check
echo ────────────────────────────────────────────────────────────────
curl -s http://localhost:8080/api/local-etl/health
echo.
echo.

echo Test 2: Get Statistics
echo ────────────────────────────────────────────────────────────────
curl -s http://localhost:8080/api/local-etl/stats
echo.
echo.

echo Test 3: Trigger Processing
echo ────────────────────────────────────────────────────────────────
curl -s -X POST http://localhost:8080/api/local-etl/process
echo.
echo.

echo Waiting for processing to complete...
timeout /t 10 /nobreak >nul

echo Test 4: Check Statistics Again
echo ────────────────────────────────────────────────────────────────
curl -s http://localhost:8080/api/local-etl/stats
echo.
echo.

echo Test 5: Check Output Files
echo ────────────────────────────────────────────────────────────────
docker exec etl-app-local ls -la /app/output/
echo.

echo Test 6: View Processing Logs (Recent Entries)
echo ────────────────────────────────────────────────────────────────
docker exec etl-postgres-local psql -U etluser -d etldb -c "SELECT record_key, status, stage, attempt_number, created_at FROM processing_logs ORDER BY created_at DESC LIMIT 10;"
echo.

echo.
echo ╔════════════════════════════════════════════════════════════════╗
echo ║                      Tests Complete                            ║
echo ╚════════════════════════════════════════════════════════════════╝
pause
