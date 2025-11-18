# Dynamic ETL Configuration Guide

This guide explains how to configure the ETL process using YAML configuration files. The ETL system is now completely dynamic and can work with any table or data structure without code changes.

## Configuration Files

### 1. `etl-config.yml` - Table Mappings

Defines how to extract and transform data for each table.

**Location**: `src/main/resources/etl-config.yml`

### 2. `data-dictionary.yml` - Data Dictionary

Standardizes data types, transformations, and business terms.

**Location**: `src/main/resources/data-dictionary.yml`

---

## Table Configuration

### Basic Structure

```yaml
tables:
  - sourceTable: my_table           # Database table name
    jsonColumn: json_data           # Column containing JSON
    keyColumn: record_key            # Primary key column
    query: "SELECT..."              # Custom query (optional)
    batchSize: 100                  # Processing batch size

    fieldMappings: {}               # Field transformations
    nestedObjects: {}               # Nested object handling
    arrayFields: {}                 # Array handling
    duckdb: {}                      # DuckDB configuration
```

### Field Mappings

Map JSON fields to CSV columns with transformations:

```yaml
fieldMappings:
  customerName:
    sourcePath: customerName        # JSON path (supports dot notation)
    targetColumn: customer_name     # CSV column name
    dataType: VARCHAR              # DuckDB data type
    transformation: trim           # Transformation to apply
    defaultValue: "Unknown"        # Default if null
    validations:                   # Validation rules
      - type: regex
        pattern: "^[A-Za-z\\s]+$"
        message: "Name must contain only letters"
```

### Supported Transformations

Built-in transformations:
- `uppercase` - Convert to uppercase
- `lowercase` - Convert to lowercase
- `trim` - Remove whitespace
- `capitalize` - Capitalize first letter
- `remove_spaces` - Remove all spaces
- `phone_format` - Format phone numbers (+1-XXX-XXX-XXXX)

### Data Types

Supported DuckDB data types:
- `VARCHAR`, `VARCHAR(n)`, `TEXT`
- `INTEGER`, `INT`, `BIGINT`
- `DECIMAL(p,s)`, `NUMERIC`, `DOUBLE`
- `BOOLEAN`, `BOOL`
- `DATE`, `TIMESTAMP`

### Nested Objects

Handle nested JSON objects:

```yaml
nestedObjects:
  address:
    sourcePath: address            # JSON path to object
    targetTable: customer_address  # Target CSV table name
    fieldMappings:                 # Field mappings for nested object
      street:
        sourcePath: street
        targetColumn: street
        dataType: VARCHAR
      city:
        sourcePath: city
        targetColumn: city
        dataType: VARCHAR

    # Nested objects within nested objects
    nestedObjects:
      coordinates:
        sourcePath: coordinates
        targetTable: address_coordinates
        fieldMappings:
          latitude:
            sourcePath: latitude
            targetColumn: lat
            dataType: DECIMAL(10,8)
```

### Array Fields

Handle JSON arrays:

```yaml
arrayFields:
  orders:
    sourcePath: orders              # JSON path to array
    targetTable: customer_orders    # Target CSV table
    includeIndex: true              # Include array_index column
    itemMappings:                   # Field mappings for array items
      orderId:
        sourcePath: orderId
        targetColumn: order_id
        dataType: VARCHAR
      amount:
        sourcePath: amount
        targetColumn: order_amount
        dataType: DECIMAL(10,2)
```

### DuckDB Configuration

Configure DuckDB table properties:

```yaml
duckdb:
  primaryKey: customer_id           # Primary key
  indexes:                          # Indexes to create
    - customer_name
    - email
  foreignKeys:                      # Foreign key relationships
    - column: customer_id
      referencedTable: orders
      referencedColumn: customer_id
  tableProperties:                  # DuckDB table properties
    compression: zstd
    row_group_size: "100000"
  partition:                        # Partitioning (optional)
    type: hash
    column: customer_id
    partitions: 4
```

---

## Data Dictionary

### Data Types

Define reusable data type definitions:

```yaml
dataTypes:
  email:
    name: email
    duckdbType: VARCHAR
    format: "username@domain.com"
    validationPattern: "^[A-Za-z0-9+_.-]+@(.+)$"
    description: "Email address"
    examples:
      - "john@example.com"
```

### Transformations

Define custom transformations:

```yaml
transformations:
  phone_format:
    name: phone_format
    implementationClass: com.etl.transformation.PhoneFormatTransformation
    description: "Format phone number"
    parameters:
      country: "US"
      format: "+1-XXX-XXX-XXXX"
```

### Business Terms

Standardize business terminology:

```yaml
businessTerms:
  customer_id:
    name: customer_id
    definition: "Unique identifier for a customer"
    synonyms:
      - "customerId"
      - "customer_number"
    standardFieldName: customer_id
```

---

## Complete Example

### JSON Input

```json
{
  "customerId": "CUST-001",
  "customerName": "  ACME Corp  ",
  "email": "contact@acme.com",
  "annualRevenue": 5000000.50,
  "address": {
    "street": "123 Main St",
    "city": "New York",
    "state": "ny",
    "zipCode": "10001"
  },
  "phoneNumbers": [
    "5551234567",
    "5559876543"
  ],
  "orders": [
    {
      "orderId": "ORD-001",
      "orderDate": "2024-01-15",
      "amount": 1500.00
    },
    {
      "orderId": "ORD-002",
      "orderDate": "2024-02-20",
      "amount": 2500.00
    }
  ]
}
```

### Configuration

```yaml
tables:
  - sourceTable: customers
    jsonColumn: data
    keyColumn: id

    fieldMappings:
      customerId:
        sourcePath: customerId
        targetColumn: customer_id
        dataType: VARCHAR

      customerName:
        sourcePath: customerName
        targetColumn: customer_name
        dataType: VARCHAR
        transformation: trim

      email:
        sourcePath: email
        targetColumn: email
        dataType: VARCHAR
        validations:
          - type: regex
            pattern: "^[A-Za-z0-9+_.-]+@(.+)$"
            message: "Invalid email"

      annualRevenue:
        sourcePath: annualRevenue
        targetColumn: annual_revenue
        dataType: DECIMAL(15,2)

    nestedObjects:
      address:
        sourcePath: address
        targetTable: customer_addresses
        fieldMappings:
          street:
            sourcePath: street
            targetColumn: street
            dataType: VARCHAR
          city:
            sourcePath: city
            targetColumn: city
            dataType: VARCHAR
          state:
            sourcePath: state
            targetColumn: state
            dataType: VARCHAR(2)
            transformation: uppercase
          zipCode:
            sourcePath: zipCode
            targetColumn: zip_code
            dataType: VARCHAR(10)

    arrayFields:
      phoneNumbers:
        sourcePath: phoneNumbers
        targetTable: customer_phones
        includeIndex: false
        itemMappings:
          phone:
            sourcePath: .
            targetColumn: phone_number
            dataType: VARCHAR(20)
            transformation: phone_format

      orders:
        sourcePath: orders
        targetTable: customer_orders
        includeIndex: true
        itemMappings:
          orderId:
            sourcePath: orderId
            targetColumn: order_id
            dataType: VARCHAR
          orderDate:
            sourcePath: orderDate
            targetColumn: order_date
            dataType: DATE
          amount:
            sourcePath: amount
            targetColumn: order_amount
            dataType: DECIMAL(10,2)

    duckdb:
      primaryKey: customer_id
      indexes:
        - customer_name
        - email
```

### Output CSV Files

**customers.csv**
```csv
customer_id,customer_name,email,annual_revenue
CUST-001,ACME Corp,contact@acme.com,5000000.50
```

**customer_addresses.csv**
```csv
parent_id,street,city,state,zip_code
CUST-001,123 Main St,New York,NY,10001
```

**customer_phones.csv**
```csv
parent_id,phone_number
CUST-001,+1-555-123-4567
CUST-001,+1-555-987-6543
```

**customer_orders.csv**
```csv
parent_id,array_index,order_id,order_date,order_amount
CUST-001,0,ORD-001,2024-01-15,1500.00
CUST-001,1,ORD-002,2024-02-20,2500.00
```

---

## Validation Rules

### Regex Validation

```yaml
validations:
  - type: regex
    pattern: "^[A-Z]{2}$"
    message: "Must be 2 uppercase letters"
```

### Length Validation

```yaml
validations:
  - type: length
    pattern: "5,10"  # min,max
    message: "Length must be between 5 and 10"
```

### Range Validation

```yaml
validations:
  - type: range
    pattern: "0,100"  # min,max
    message: "Value must be between 0 and 100"
```

---

## Advanced Features

### Dot Notation for Nested Fields

Access deeply nested fields:

```yaml
fieldMappings:
  coordinateLat:
    sourcePath: address.coordinates.latitude
    targetColumn: lat
    dataType: DECIMAL(10,8)
```

### Custom Transformations

Create custom transformation classes:

```java
@Component("myCustomTransformation")
public class MyCustomTransformation implements FieldTransformation {
    public String transform(String value) {
        // Your logic here
        return transformedValue;
    }
}
```

Then reference in config:

```yaml
fieldMappings:
  customField:
    sourcePath: myField
    targetColumn: my_field
    dataType: VARCHAR
    transformation: custom
    transformationClass: com.etl.transformation.MyCustomTransformation
```

---

## Best Practices

1. **Use Data Dictionary**: Define reusable data types and transformations
2. **Validate Early**: Add validations to catch bad data during ETL
3. **Standardize Names**: Use business terms for consistency
4. **Document Changes**: Comment your configuration files
5. **Test Incrementally**: Test each table configuration separately
6. **Version Control**: Keep configurations in git
7. **Use Defaults**: Provide sensible default values
8. **Optimize Batch Size**: Tune based on your data volume

---

## Troubleshooting

### Configuration Not Loading

Check logs for:
```
Loaded X table configurations
```

If not found, ensure files are in `src/main/resources/`

### Transformation Not Working

Verify transformation name matches exactly (case-sensitive)

### Validation Failing

Check regex patterns - they must be Java regex format

### Performance Issues

- Reduce batch size
- Add indexes in DuckDB config
- Use compression

---

## API Endpoints

### Get Configuration

```bash
GET /api/config/tables
GET /api/config/tables/{tableName}
GET /api/config/dictionary
```

### Reload Configuration

```bash
POST /api/config/reload
```

---

## Migration Guide

To migrate existing hard-coded transformations to configuration:

1. Identify current transformation logic
2. Create field mapping in `etl-config.yml`
3. Add any custom transformations to `data-dictionary.yml`
4. Test with sample data
5. Deploy new configuration

---

## Summary

The dynamic configuration system provides:

✅ **No code changes** for new tables
✅ **Reusable transformations** via data dictionary
✅ **Validation built-in** with regex, length, range rules
✅ **DuckDB optimization** with indexes, partitions, compression
✅ **Business glossary** for standardized terminology
✅ **Version control friendly** YAML configuration

Now you can add new tables or modify transformations just by editing YAML files! 🚀
