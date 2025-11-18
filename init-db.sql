-- Database initialization script
-- Creates the data_records table and necessary indexes

CREATE TABLE IF NOT EXISTS data_records (
    id BIGSERIAL PRIMARY KEY,
    record_key VARCHAR(255) NOT NULL UNIQUE,
    json_data TEXT NOT NULL,
    processed BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP,
    processed_at TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

-- Create indexes for better query performance
CREATE INDEX IF NOT EXISTS idx_processed ON data_records(processed);
CREATE INDEX IF NOT EXISTS idx_created_at ON data_records(created_at);
CREATE INDEX IF NOT EXISTS idx_record_key ON data_records(record_key);

-- Insert sample data for testing
INSERT INTO data_records (record_key, json_data, processed, created_at, updated_at)
VALUES
(
    'SAMPLE-001',
    '{
        "customerId": "CUST-12345",
        "customerName": "TechCorp Industries",
        "industry": "Technology",
        "annualRevenue": 50000000,
        "employees": 500,
        "headquarters": {
            "street": "100 Tech Boulevard",
            "city": "San Francisco",
            "state": "CA",
            "zipCode": "94105",
            "country": "USA"
        },
        "contacts": [
            {
                "firstName": "John",
                "lastName": "Smith",
                "title": "CEO",
                "email": "john.smith@techcorp.com",
                "phone": "+1-555-0100"
            },
            {
                "firstName": "Sarah",
                "lastName": "Johnson",
                "title": "CTO",
                "email": "sarah.johnson@techcorp.com",
                "phone": "+1-555-0101"
            }
        ],
        "orders": [
            {
                "orderId": "ORD-2024-001",
                "orderDate": "2024-01-15",
                "totalAmount": 125000.00,
                "status": "completed",
                "items": [
                    {
                        "productId": "PROD-500",
                        "productName": "Enterprise Software License",
                        "quantity": 100,
                        "unitPrice": 1000.00,
                        "discount": 0.20
                    },
                    {
                        "productId": "PROD-501",
                        "productName": "Premium Support Package",
                        "quantity": 1,
                        "unitPrice": 25000.00,
                        "discount": 0.00
                    }
                ],
                "shippingAddress": {
                    "street": "100 Tech Boulevard",
                    "city": "San Francisco",
                    "state": "CA",
                    "zipCode": "94105"
                }
            },
            {
                "orderId": "ORD-2024-002",
                "orderDate": "2024-02-01",
                "totalAmount": 75000.00,
                "status": "processing",
                "items": [
                    {
                        "productId": "PROD-502",
                        "productName": "Cloud Storage (1TB)",
                        "quantity": 50,
                        "unitPrice": 1500.00,
                        "discount": 0.00
                    }
                ],
                "shippingAddress": {
                    "street": "200 Innovation Way",
                    "city": "Austin",
                    "state": "TX",
                    "zipCode": "78701"
                }
            }
        ],
        "metadata": {
            "createdDate": "2020-05-15",
            "lastModified": "2024-02-10",
            "salesRepId": "REP-789",
            "customerSegment": "Enterprise",
            "tags": ["technology", "enterprise", "high-value"]
        }
    }',
    FALSE,
    NOW(),
    NOW()
),
(
    'SAMPLE-002',
    '{
        "customerId": "CUST-67890",
        "customerName": "RetailMax Inc",
        "industry": "Retail",
        "annualRevenue": 25000000,
        "employees": 250,
        "headquarters": {
            "street": "456 Commerce Street",
            "city": "Chicago",
            "state": "IL",
            "zipCode": "60601",
            "country": "USA"
        },
        "contacts": [
            {
                "firstName": "Michael",
                "lastName": "Brown",
                "title": "President",
                "email": "michael.brown@retailmax.com",
                "phone": "+1-555-0200"
            }
        ],
        "orders": [
            {
                "orderId": "ORD-2024-003",
                "orderDate": "2024-01-20",
                "totalAmount": 45000.00,
                "status": "shipped",
                "items": [
                    {
                        "productId": "PROD-100",
                        "productName": "POS System",
                        "quantity": 10,
                        "unitPrice": 4500.00,
                        "discount": 0.00
                    }
                ],
                "shippingAddress": {
                    "street": "456 Commerce Street",
                    "city": "Chicago",
                    "state": "IL",
                    "zipCode": "60601"
                }
            }
        ],
        "metadata": {
            "createdDate": "2019-03-10",
            "lastModified": "2024-01-22",
            "salesRepId": "REP-456",
            "customerSegment": "Mid-Market",
            "tags": ["retail", "pos-systems"]
        }
    }',
    FALSE,
    NOW(),
    NOW()
);

COMMENT ON TABLE data_records IS 'Stores raw data records with JSON payloads for ETL processing';
COMMENT ON COLUMN data_records.json_data IS 'JSON CLOB containing the raw data to be transformed';
COMMENT ON COLUMN data_records.processed IS 'Flag indicating whether the record has been processed';
