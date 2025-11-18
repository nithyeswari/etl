#!/bin/bash

# Script to test complex JSON conversion and DuckDB loading

echo "=== JSON to CSV ETL - Complex Example Test ==="
echo ""

# Wait for services to be ready
echo "Waiting for services to be ready..."
sleep 10

# Insert complex test record
echo "1. Inserting complex JSON record into database..."

docker-compose exec -T postgres psql -U etluser -d etldb <<EOF
INSERT INTO data_records (record_key, json_data, processed, created_at, updated_at)
VALUES (
    'COMPLEX-TEST-001',
    '{
        "companyId": "COMP-12345",
        "companyName": "Global Tech Solutions Inc",
        "industry": "Software & Technology",
        "foundedYear": 2010,
        "isPublic": true,
        "annualRevenue": 150000000.50,
        "employeeCount": 1500,
        "headquarters": {
            "street": "500 Innovation Drive",
            "suite": "Suite 200",
            "city": "San Francisco",
            "state": "CA",
            "zipCode": "94105",
            "country": "USA",
            "coordinates": {
                "latitude": 37.7749,
                "longitude": -122.4194
            }
        },
        "branches": [
            {
                "branchId": "BR-001",
                "city": "New York",
                "employeeCount": 300,
                "established": "2015-06-01"
            },
            {
                "branchId": "BR-002",
                "city": "Austin",
                "employeeCount": 200,
                "established": "2018-03-15"
            },
            {
                "branchId": "BR-003",
                "city": "Seattle",
                "employeeCount": 150,
                "established": "2020-09-01"
            }
        ],
        "executives": [
            {
                "executiveId": "EX-001",
                "firstName": "Sarah",
                "lastName": "Johnson",
                "title": "CEO",
                "email": "sarah.johnson@globaltech.com",
                "phone": "+1-555-0100",
                "startDate": "2010-01-01",
                "compensation": {
                    "baseSalary": 500000,
                    "bonus": 250000,
                    "stockOptions": 100000
                }
            },
            {
                "executiveId": "EX-002",
                "firstName": "Michael",
                "lastName": "Chen",
                "title": "CTO",
                "email": "michael.chen@globaltech.com",
                "phone": "+1-555-0101",
                "startDate": "2012-03-15",
                "compensation": {
                    "baseSalary": 450000,
                    "bonus": 200000,
                    "stockOptions": 75000
                }
            },
            {
                "executiveId": "EX-003",
                "firstName": "Emily",
                "lastName": "Rodriguez",
                "title": "CFO",
                "email": "emily.rodriguez@globaltech.com",
                "phone": "+1-555-0102",
                "startDate": "2014-07-01",
                "compensation": {
                    "baseSalary": 400000,
                    "bonus": 175000,
                    "stockOptions": 60000
                }
            }
        ],
        "products": [
            {
                "productId": "PROD-500",
                "productName": "Enterprise Cloud Platform",
                "category": "SaaS",
                "launchDate": "2015-01-15",
                "pricing": {
                    "basePrice": 10000,
                    "currency": "USD",
                    "billingCycle": "monthly"
                },
                "features": [
                    "Unlimited Storage",
                    "24/7 Support",
                    "Advanced Analytics",
                    "API Access"
                ],
                "customers": [
                    {
                        "customerId": "CUST-1001",
                        "customerName": "ACME Corporation",
                        "since": "2016-03-01",
                        "subscriptionTier": "Enterprise",
                        "monthlyValue": 50000
                    },
                    {
                        "customerId": "CUST-1002",
                        "customerName": "TechStart Inc",
                        "since": "2017-06-15",
                        "subscriptionTier": "Professional",
                        "monthlyValue": 25000
                    }
                ]
            },
            {
                "productId": "PROD-600",
                "productName": "AI Analytics Suite",
                "category": "Analytics",
                "launchDate": "2020-09-01",
                "pricing": {
                    "basePrice": 15000,
                    "currency": "USD",
                    "billingCycle": "monthly"
                },
                "features": [
                    "Machine Learning",
                    "Predictive Analytics",
                    "Real-time Dashboards",
                    "Custom Reports"
                ],
                "customers": [
                    {
                        "customerId": "CUST-2001",
                        "customerName": "DataCorp Ltd",
                        "since": "2021-01-01",
                        "subscriptionTier": "Enterprise",
                        "monthlyValue": 75000
                    }
                ]
            }
        ],
        "financials": {
            "fiscalYear": 2024,
            "quarters": [
                {
                    "quarter": "Q1",
                    "revenue": 35000000,
                    "expenses": 28000000,
                    "profit": 7000000,
                    "revenueBreakdown": {
                        "subscriptions": 25000000,
                        "services": 8000000,
                        "other": 2000000
                    }
                },
                {
                    "quarter": "Q2",
                    "revenue": 38000000,
                    "expenses": 29000000,
                    "profit": 9000000,
                    "revenueBreakdown": {
                        "subscriptions": 28000000,
                        "services": 8500000,
                        "other": 1500000
                    }
                },
                {
                    "quarter": "Q3",
                    "revenue": 40000000,
                    "expenses": 30000000,
                    "profit": 10000000,
                    "revenueBreakdown": {
                        "subscriptions": 30000000,
                        "services": 9000000,
                        "other": 1000000
                    }
                }
            ]
        },
        "certifications": [
            "ISO 27001",
            "SOC 2 Type II",
            "GDPR Compliant",
            "HIPAA Certified"
        ],
        "partnerships": [
            {
                "partnerId": "PART-001",
                "partnerName": "AWS",
                "partnershipType": "Cloud Infrastructure",
                "since": "2012-01-01",
                "status": "Active"
            },
            {
                "partnerId": "PART-002",
                "partnerName": "Microsoft",
                "partnershipType": "Technology Integration",
                "since": "2018-06-15",
                "status": "Active"
            }
        ],
        "metadata": {
            "lastUpdated": "2024-11-17T10:30:00Z",
            "dataVersion": "2.1",
            "source": "CRM System",
            "confidentialityLevel": "Internal"
        }
    }',
    FALSE,
    NOW(),
    NOW()
);
EOF

echo "✓ Complex JSON record inserted"
echo ""

# Trigger ETL extraction
echo "2. Triggering ETL extraction..."
curl -X POST http://localhost:8080/api/etl/extract
echo ""
echo "✓ ETL extraction triggered"
echo ""

# Wait for processing
echo "3. Waiting for processing to complete (30 seconds)..."
sleep 30

# Check if files were created
echo "4. Checking generated CSV files..."
docker-compose exec etl-app ls -lh /app/output/COMPLEX-TEST-001/
echo ""

# Show sample of generated files
echo "5. Sample of generated CSV files:"
echo ""
echo "=== main.csv (Company Info) ==="
docker-compose exec etl-app head -5 /app/output/COMPLEX-TEST-001/main.csv
echo ""

echo "=== main_branches.csv (Branches) ==="
docker-compose exec etl-app cat /app/output/COMPLEX-TEST-001/main_branches.csv
echo ""

echo "=== main_executives.csv (Executives) ==="
docker-compose exec etl-app head -5 /app/output/COMPLEX-TEST-001/main_executives.csv
echo ""

echo "=== main_products.csv (Products) ==="
docker-compose exec etl-app cat /app/output/COMPLEX-TEST-001/main_products.csv
echo ""

# Show metadata
echo "6. Checking metadata file..."
docker-compose exec etl-app cat /app/output/COMPLEX-TEST-001/_metadata.json
echo ""

# Show DuckDB load script
echo "7. Generated DuckDB load script:"
docker-compose exec etl-app cat /app/output/COMPLEX-TEST-001/load_duckdb.sql
echo ""

echo "=== Test Complete ==="
echo ""
echo "To load data into DuckDB manually:"
echo "1. docker-compose exec etl-app sh"
echo "2. cd /app/output/COMPLEX-TEST-001"
echo "3. duckdb mydata.db < load_duckdb.sql"
echo "4. duckdb mydata.db"
echo "5. SELECT * FROM main;"
