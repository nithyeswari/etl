@echo off
echo Cleaning up existing containers...

docker-compose -f docker-compose-local.yml down 2>nul
docker stop etl-postgres-local 2>nul
docker rm etl-postgres-local 2>nul
docker stop etl-app-local 2>nul
docker rm etl-app-local 2>nul

echo ✓ Cleanup complete
pause
