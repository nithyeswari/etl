# Simple Configuration Guide - Auto-Discovery Mode

## TL;DR - Zero Config Mode

**Don't want to configure anything?** Just point to your table:

```yaml
tables:
  - sourceTable: my_table
    jsonColumn: data
    keyColumn: id
```

That's it! The system will:
- ✅ Auto-discover all JSON fields
- ✅ Convert camelCase → snake_case
- ✅ Infer data types (dates, numbers, booleans)
- ✅ Handle nested objects → separate CSVs
- ✅ Handle arrays → separate CSVs with indexes
- ✅ Create DuckDB-optimized schemas
- ✅ Add foreign keys automatically

---

## How Auto-Discovery Works

### Example JSON (no config needed!)

```json
{
  "customerId": "CUST-001",
  "customerName": "ACME Corp",
  "annualRevenue": 5000000,
  "isActive": true,
  "createdDate": "2024-01-15",
  "headquarters": {
    "street": "123 Main St",
    "city": "New York",
    "zipCode": "10001"
  },
  "phoneNumbers": ["555-1234", "555-5678"],
  "orders": [
    {
      "orderId": "ORD-001",
      "amount": 1500.00,
      "orderDate": "2024-01-15"
    }
  ]
}
```

### Auto-Generated CSV Files

**main.csv** (simple fields)
```csv
id,customer_id,customer_name,annual_revenue,is_active,created_date
rec-001,CUST-001,ACME Corp,5000000,true,2024-01-15
```

**main_headquarters.csv** (nested object)
```csv
parent_id,id,street,city,zip_code
rec-001,rec-001_headquarters,123 Main St,New York,10001
```

**main_phone_numbers.csv** (simple array)
```csv
parent_id,array_index,value
rec-001,0,555-1234
rec-001,1,555-5678
```

**main_orders.csv** (object array)
```csv
parent_id,array_index,order_id,amount,order_date
rec-001,0,ORD-001,1500.00,2024-01-15
```

---

## Smart Defaults

### Automatic Field Naming
```
camelCase      → snake_case
PascalCase     → pascal_case
UPPERCASE      → uppercase (unchanged)
with.dots      → with_dots
with-dashes    → with_dashes
```

### Automatic Type Inference
```
"2024-01-15"           → DATE
"2024-01-15T10:30:00Z" → TIMESTAMP
"true" / "false"       → BOOLEAN
"123"                  → INTEGER
"123.45"               → DECIMAL
"hello"                → VARCHAR
```

### Automatic Table Creation
```
JSON Structure         → CSV Table
─────────────────────────────────────
Root object           → main.csv
Nested object         → main_objectname.csv
Array of values       → main_arrayname.csv
Array of objects      → main_arrayname.csv
Deeply nested         → main_obj1_obj2.csv
```

---

## Default Settings

All defaults are in `src/main/resources/etl-defaults.yml`:

```yaml
defaults:
  autoDiscovery:
    maxNestingDepth: 10        # How deep to traverse
    maxArraySize: 10000        # Max array items

  naming:
    convertToSnakeCase: true   # Auto snake_case

  typeInference:
    detectDates: true          # Auto-detect dates
    detectBooleans: true       # Auto-detect booleans

  transformations:
    trimStrings: true          # Auto-trim whitespace
```

---

## Minimal Configuration Examples

### Example 1: Just Point to Table

```yaml
tables:
  - sourceTable: customers
    jsonColumn: data
    keyColumn: customer_id
```

Everything else is automatic!

### Example 2: Override One Field

```yaml
tables:
  - sourceTable: customers
    jsonColumn: data
    keyColumn: customer_id

    fieldMappings:
      # Only configure what's different
      email:
        transformation: lowercase
```

All other fields use auto-discovery!

### Example 3: Custom Batch Size

```yaml
tables:
  - sourceTable: large_table
    jsonColumn: data
    keyColumn: id
    batchSize: 5000  # Override default
```

### Example 4: Skip Nested Object

```yaml
tables:
  - sourceTable: products
    jsonColumn: data
    keyColumn: id

    # Ignore specific nested objects
    ignore:
      - metadata
      - internal_data
```

---

## Configuration Levels (Priority)

1. **Table-specific config** (highest priority)
2. **Data dictionary**
3. **Default settings**
4. **Built-in smart defaults** (lowest priority)

---

## When to Add Configuration

### ✅ Let Auto-Discovery Handle:
- Standard field names
- Simple transformations
- Nested objects
- Arrays
- Type inference
- Foreign keys

### 🔧 Add Config For:
- Complex business logic
- Custom transformations
- Specific validation rules
- Non-standard naming
- Performance tuning

---

## Progressive Configuration

Start simple, add config as needed:

### Step 1: Zero Config
```yaml
tables:
  - sourceTable: my_table
    jsonColumn: data
    keyColumn: id
```

### Step 2: Add Field Mapping (if needed)
```yaml
tables:
  - sourceTable: my_table
    jsonColumn: data
    keyColumn: id
    fieldMappings:
      email:
        transformation: lowercase
        validations:
          - type: regex
            pattern: "^[A-Za-z0-9+_.-]+@(.+)$"
```

### Step 3: Add DuckDB Optimization (if needed)
```yaml
tables:
  - sourceTable: my_table
    jsonColumn: data
    keyColumn: id
    duckdb:
      indexes:
        - email
        - customer_name
      compression: zstd
```

---

## Auto-Discovery Limitations

### What Auto-Discovery Can't Do:
- Complex business rules
- Cross-field validations
- Custom transformations (beyond built-ins)
- Specific column ordering
- Conditional logic

For these, add minimal configuration!

---

## Performance Tips

### Default Settings are Optimized For:
- JSON < 1MB per record
- Nesting depth < 10 levels
- Arrays < 10,000 items
- Batch processing

### Override for Large Data:
```yaml
defaults:
  autoDiscovery:
    maxArraySize: 100000     # Increase for large arrays
  processing:
    batchSize: 5000          # Increase batch size
```

---

## Troubleshooting

### Issue: Column names too long
**Solution:**
```yaml
defaults:
  naming:
    maxColumnNameLength: 63
    abbreviateCommonWords: true
```

### Issue: Too many nested tables
**Solution:**
```yaml
defaults:
  autoDiscovery:
    maxNestingDepth: 5       # Reduce depth
```

### Issue: Wrong data types
**Solution:** Add specific field mapping
```yaml
fieldMappings:
  zipCode:
    dataType: VARCHAR        # Force VARCHAR instead of auto-detected INT
```

---

## Summary

### With Auto-Discovery:
✅ **3-line configuration** for most tables
✅ **No field mapping needed** - all fields auto-discovered
✅ **Smart type inference** - dates, numbers, booleans detected
✅ **Automatic relationships** - foreign keys created
✅ **DuckDB optimized** - compression, indexes, partitioning

### Only Configure When You Need:
- Custom transformations
- Validation rules
- Performance tuning
- Business logic

**Start with zero config, add only what you need!** 🚀
