#!/bin/bash

# Migration Verification Script
# Verifies that the new architecture is properly set up

echo "============================================"
echo "ETL Architecture Migration Verification"
echo "============================================"
echo ""

# Colors
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Counters
PASSED=0
FAILED=0

# Function to check if file exists
check_file() {
    if [ -f "$1" ]; then
        echo -e "${GREEN}✓${NC} $1"
        ((PASSED++))
        return 0
    else
        echo -e "${RED}✗${NC} $1 (missing)"
        ((FAILED++))
        return 1
    fi
}

# Function to check if directory exists
check_dir() {
    if [ -d "$1" ]; then
        echo -e "${GREEN}✓${NC} $1"
        ((PASSED++))
        return 0
    else
        echo -e "${RED}✗${NC} $1 (missing)"
        ((FAILED++))
        return 1
    fi
}

echo "1. Checking Core Architecture Files..."
echo "--------------------------------------"
check_file "src/main/java/com/etl/core/contract/DataSource.java"
check_file "src/main/java/com/etl/core/contract/Transformer.java"
check_file "src/main/java/com/etl/core/contract/DataWriter.java"
check_file "src/main/java/com/etl/core/contract/Pipeline.java"
check_file "src/main/java/com/etl/core/model/DataRecord.java"
check_file "src/main/java/com/etl/core/model/TransformedData.java"
echo ""

echo "2. Checking Infrastructure Layer..."
echo "------------------------------------"
check_file "src/main/java/com/etl/infrastructure/datasource/JdbcDataSource.java"
check_file "src/main/java/com/etl/infrastructure/transformation/JsonFlattener.java"
check_file "src/main/java/com/etl/infrastructure/writer/CsvDataWriter.java"
check_file "src/main/java/com/etl/infrastructure/pipeline/EtlPipeline.java"
check_file "src/main/java/com/etl/infrastructure/pipeline/PipelineOrchestrator.java"
echo ""

echo "3. Checking Parallel Processing..."
echo "-----------------------------------"
check_file "src/main/java/com/etl/infrastructure/parallel/VirtualThreadExecutor.java"
check_file "src/main/java/com/etl/infrastructure/parallel/StructuredTaskScope.java"
check_file "src/main/java/com/etl/infrastructure/parallel/ParallelStreamProcessor.java"
echo ""

echo "4. Checking API & Configuration..."
echo "-----------------------------------"
check_file "src/main/java/com/etl/api/EtlRestController.java"
check_file "src/main/java/com/etl/config/EtlConfiguration.java"
check_file "src/main/java/com/etl/config/VirtualThreadConfiguration.java"
echo ""

echo "5. Checking Tests..."
echo "--------------------"
check_file "src/test/java/com/etl/infrastructure/pipeline/EtlPipelineIntegrationTest.java"
check_file "src/test/java/com/etl/infrastructure/pipeline/PipelineOrchestratorTest.java"
echo ""

echo "6. Checking Documentation..."
echo "-----------------------------"
check_file "ARCHITECTURE.md"
check_file "EXAMPLES.md"
check_file "MIGRATION_GUIDE.md"
check_file "IMPLEMENTATION_SUMMARY.md"
check_file "FULL_MIGRATION_COMPLETE.md"
echo ""

echo "7. Checking Database Migrations..."
echo "-----------------------------------"
check_file "src/main/resources/db/migration/V1_0__initial_schema.sql"
check_file "src/main/resources/db/migration/V1_1__optimize_for_jdbc.sql"
check_file "src/main/resources/db/migration/README.md"
echo ""

echo "8. Checking Configuration..."
echo "-----------------------------"
check_file "pom.xml"
check_file "src/main/resources/application.yml"

# Check if JPA was removed from pom.xml
if grep -q "spring-boot-starter-data-jpa" pom.xml; then
    echo -e "${RED}✗${NC} pom.xml still contains spring-boot-starter-data-jpa"
    ((FAILED++))
else
    echo -e "${GREEN}✓${NC} JPA dependency removed from pom.xml"
    ((PASSED++))
fi

# Check if JDBC is present
if grep -q "spring-boot-starter-jdbc" pom.xml; then
    echo -e "${GREEN}✓${NC} JDBC dependency present in pom.xml"
    ((PASSED++))
else
    echo -e "${RED}✗${NC} JDBC dependency missing from pom.xml"
    ((FAILED++))
fi

echo ""
echo "9. Checking Controllers..."
echo "--------------------------"

# Check if controllers were updated
if grep -q "PipelineOrchestrator" src/main/java/com/etl/controller/EtlController.java; then
    echo -e "${GREEN}✓${NC} EtlController updated to use PipelineOrchestrator"
    ((PASSED++))
else
    echo -e "${YELLOW}!${NC} EtlController not updated (may still use old architecture)"
    echo "  Run: See MIGRATION_GUIDE.md for controller updates"
fi

if grep -q "PipelineOrchestrator" src/main/java/com/etl/controller/LocalEtlController.java; then
    echo -e "${GREEN}✓${NC} LocalEtlController updated to use PipelineOrchestrator"
    ((PASSED++))
else
    echo -e "${YELLOW}!${NC} LocalEtlController not updated (may still use old architecture)"
fi

echo ""
echo "============================================"
echo "Verification Summary"
echo "============================================"
echo -e "${GREEN}Passed: $PASSED${NC}"
echo -e "${RED}Failed: $FAILED${NC}"
echo ""

if [ $FAILED -eq 0 ]; then
    echo -e "${GREEN}✓ Migration verification successful!${NC}"
    echo ""
    echo "Next steps:"
    echo "1. Run tests:           mvn clean test"
    echo "2. Start application:   mvn spring-boot:run"
    echo "3. Test endpoints:      curl http://localhost:8080/actuator/health"
    echo "4. Read:                FULL_MIGRATION_COMPLETE.md"
    exit 0
else
    echo -e "${RED}✗ Migration verification failed!${NC}"
    echo ""
    echo "Some files are missing. Please check:"
    echo "1. IMPLEMENTATION_SUMMARY.md - For complete file list"
    echo "2. MIGRATION_GUIDE.md - For migration steps"
    echo ""
    exit 1
fi
