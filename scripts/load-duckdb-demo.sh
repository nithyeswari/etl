#!/bin/bash

# Demo script to load CSV files into DuckDB and run queries

echo "=== DuckDB Loading Demo ==="
echo ""

# Install DuckDB in the container if not present
echo "1. Preparing DuckDB..."
docker-compose exec -T etl-app sh -c "apk add --no-cache curl && \
    curl -LO https://github.com/duckdb/duckdb/releases/download/v0.9.2/duckdb_cli-linux-amd64.zip && \
    unzip -o duckdb_cli-linux-amd64.zip && \
    mv duckdb /usr/local/bin/ && \
    chmod +x /usr/local/bin/duckdb"

echo "✓ DuckDB ready"
echo ""

# Load data into DuckDB
echo "2. Loading CSV files into DuckDB..."
docker-compose exec -T etl-app sh -c "cd /app/output/COMPLEX-TEST-001 && duckdb mydata.db < load_duckdb.sql"
echo "✓ Data loaded"
echo ""

# Run sample queries
echo "3. Running sample queries..."
echo ""

echo "=== Query 1: Company Overview ==="
docker-compose exec -T etl-app duckdb /app/output/COMPLEX-TEST-001/mydata.db <<EOF
SELECT
    id,
    companyName,
    industry,
    annualRevenue,
    employeeCount,
    foundedYear
FROM main;
EOF
echo ""

echo "=== Query 2: All Branches ==="
docker-compose exec -T etl-app duckdb /app/output/COMPLEX-TEST-001/mydata.db <<EOF
SELECT
    branchId,
    city,
    employeeCount,
    established
FROM main_branches
ORDER BY employeeCount DESC;
EOF
echo ""

echo "=== Query 3: Executives with Compensation ==="
docker-compose exec -T etl-app duckdb /app/output/COMPLEX-TEST-001/mydata.db <<EOF
SELECT
    firstName || ' ' || lastName as name,
    title,
    email,
    baseSalary,
    bonus,
    baseSalary + bonus as totalCash
FROM main_executives
JOIN main_executives_compensation ON main_executives.id = main_executives_compensation.parent_id
ORDER BY totalCash DESC;
EOF
echo ""

echo "=== Query 4: Products with Customer Count ==="
docker-compose exec -T etl-app duckdb /app/output/COMPLEX-TEST-001/mydata.db <<EOF
SELECT
    p.productName,
    p.category,
    COUNT(c.customerId) as customerCount,
    SUM(c.monthlyValue) as totalMonthlyRevenue
FROM main_products p
LEFT JOIN main_products_customers c ON p.id = c.parent_id
GROUP BY p.productName, p.category
ORDER BY totalMonthlyRevenue DESC;
EOF
echo ""

echo "=== Query 5: Quarterly Financial Performance ==="
docker-compose exec -T etl-app duckdb /app/output/COMPLEX-TEST-001/mydata.db <<EOF
SELECT
    quarter,
    revenue,
    expenses,
    profit,
    ROUND((profit * 100.0 / revenue), 2) as profitMargin,
    subscriptions,
    services,
    other
FROM main_financials_quarters fq
JOIN main_financials_quarters_revenueBreakdown rb ON fq.id = rb.parent_id
ORDER BY quarter;
EOF
echo ""

echo "=== Query 6: Complete Hierarchical View ==="
docker-compose exec -T etl-app duckdb /app/output/COMPLEX-TEST-001/mydata.db <<EOF
SELECT
    'Company' as level,
    m.companyName as name,
    NULL as parent,
    m.employeeCount as value
FROM main m
UNION ALL
SELECT
    'Branch' as level,
    b.city as name,
    m.companyName as parent,
    b.employeeCount as value
FROM main m
JOIN main_branches b ON m.id = b.parent_id
UNION ALL
SELECT
    'Product' as level,
    p.productName as name,
    m.companyName as parent,
    bp.basePrice as value
FROM main m
JOIN main_products p ON m.id = p.parent_id
JOIN main_products_pricing bp ON p.id = bp.parent_id
ORDER BY level, name;
EOF
echo ""

echo "=== Query 7: Export Data Back to CSV ==="
docker-compose exec -T etl-app duckdb /app/output/COMPLEX-TEST-001/mydata.db <<EOF
COPY (
    SELECT
        e.firstName || ' ' || e.lastName as executiveName,
        e.title,
        b.city as branchCity,
        b.employeeCount as branchSize
    FROM main_executives e
    CROSS JOIN main_branches b
    ORDER BY e.lastName, b.city
) TO '/app/output/COMPLEX-TEST-001/executive_branch_matrix.csv' (HEADER, DELIMITER ',');

SELECT 'Exported to executive_branch_matrix.csv' as result;
EOF
echo ""

echo "=== Advanced Analytics ==="
echo ""

echo "=== Analysis: Revenue Trend ==="
docker-compose exec -T etl-app duckdb /app/output/COMPLEX-TEST-001/mydata.db <<EOF
WITH quarterly_data AS (
    SELECT
        quarter,
        revenue,
        LAG(revenue) OVER (ORDER BY quarter) as prev_revenue
    FROM main_financials_quarters
)
SELECT
    quarter,
    revenue,
    prev_revenue,
    revenue - prev_revenue as growth,
    ROUND((revenue - prev_revenue) * 100.0 / prev_revenue, 2) as growthPercent
FROM quarterly_data
WHERE prev_revenue IS NOT NULL;
EOF
echo ""

echo "=== Schema Information ==="
docker-compose exec -T etl-app duckdb /app/output/COMPLEX-TEST-001/mydata.db <<EOF
SELECT
    table_name,
    COUNT(*) as column_count
FROM information_schema.columns
GROUP BY table_name
ORDER BY table_name;
EOF
echo ""

echo "=== Row Counts ==="
docker-compose exec -T etl-app duckdb /app/output/COMPLEX-TEST-001/mydata.db <<EOF
SELECT 'main' as table_name, COUNT(*) as row_count FROM main
UNION ALL SELECT 'main_branches', COUNT(*) FROM main_branches
UNION ALL SELECT 'main_executives', COUNT(*) FROM main_executives
UNION ALL SELECT 'main_products', COUNT(*) FROM main_products
UNION ALL SELECT 'main_products_customers', COUNT(*) FROM main_products_customers
UNION ALL SELECT 'main_financials_quarters', COUNT(*) FROM main_financials_quarters
ORDER BY table_name;
EOF
echo ""

echo "=== Demo Complete ==="
echo ""
echo "DuckDB database created at: /app/output/COMPLEX-TEST-001/mydata.db"
echo ""
echo "To run custom queries:"
echo "docker-compose exec etl-app duckdb /app/output/COMPLEX-TEST-001/mydata.db"
