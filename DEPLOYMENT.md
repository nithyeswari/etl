# Deployment Guide

## Table of Contents
1. [Pre-Deployment Checklist](#pre-deployment-checklist)
2. [Environment Setup](#environment-setup)
3. [Docker Deployment](#docker-deployment)
4. [Kubernetes Deployment](#kubernetes-deployment)
5. [Production Considerations](#production-considerations)
6. [Monitoring Setup](#monitoring-setup)
7. [Backup and Recovery](#backup-and-recovery)

## Pre-Deployment Checklist

- [ ] Java 17 installed
- [ ] Maven 3.9+ installed
- [ ] Docker and Docker Compose installed
- [ ] PostgreSQL database available
- [ ] Kafka cluster available
- [ ] Sufficient storage for CSV output files
- [ ] Network access configured
- [ ] Secrets/credentials prepared
- [ ] Monitoring tools configured

## Environment Setup

### 1. Database Preparation

```sql
-- Create database and user
CREATE DATABASE etldb;
CREATE USER etluser WITH ENCRYPTED PASSWORD 'your-secure-password';
GRANT ALL PRIVILEGES ON DATABASE etldb TO etluser;

-- Connect to database
\c etldb

-- Run initialization script
\i init-db.sql
```

### 2. Kafka Topic Creation

```bash
# Create topics with proper replication
kafka-topics --create \
  --bootstrap-server localhost:9092 \
  --topic data-extraction-topic \
  --partitions 3 \
  --replication-factor 3

kafka-topics --create \
  --bootstrap-server localhost:9092 \
  --topic data-transformation-topic \
  --partitions 3 \
  --replication-factor 3

kafka-topics --create \
  --bootstrap-server localhost:9092 \
  --topic file-writing-topic \
  --partitions 3 \
  --replication-factor 3

kafka-topics --create \
  --bootstrap-server localhost:9092 \
  --topic dead-letter-topic \
  --partitions 1 \
  --replication-factor 3
```

## Docker Deployment

### Development/Testing

```bash
# Build application
mvn clean package -DskipTests

# Start all services
docker-compose up -d

# Check status
docker-compose ps

# View logs
docker-compose logs -f etl-app

# Scale application
docker-compose up -d --scale etl-app=3
```

### Production with External Dependencies

Create `docker-compose.prod.yml`:

```yaml
version: '3.8'

services:
  etl-app:
    image: json-to-csv-etl:1.0.0
    deploy:
      replicas: 3
      resources:
        limits:
          cpus: '2'
          memory: 4G
        reservations:
          cpus: '1'
          memory: 2G
    environment:
      DB_URL: jdbc:postgresql://prod-db-host:5432/etldb
      DB_USERNAME: ${DB_USERNAME}
      DB_PASSWORD: ${DB_PASSWORD}
      KAFKA_BOOTSTRAP_SERVERS: kafka1:9092,kafka2:9092,kafka3:9092
      KAFKA_REPLICATION_FACTOR: 3
      SCHEDULING_ENABLED: "true"
    volumes:
      - /mnt/nfs/etl-output:/app/output
      - /var/log/etl:/app/logs
    restart: unless-stopped
```

Deploy:
```bash
docker-compose -f docker-compose.prod.yml up -d
```

## Kubernetes Deployment

### 1. Build and Push Image

```bash
# Build image
docker build -t your-registry/json-to-csv-etl:1.0.0 .

# Push to registry
docker push your-registry/json-to-csv-etl:1.0.0
```

### 2. Create Secrets

```bash
# Database credentials
kubectl create secret generic etl-secrets \
  --from-literal=database.username=etluser \
  --from-literal=database.password=your-secure-password

# Verify
kubectl get secrets
```

### 3. Create ConfigMap

```bash
kubectl create configmap etl-config \
  --from-literal=database.url=jdbc:postgresql://postgres-service:5432/etldb \
  --from-literal=kafka.bootstrap-servers=kafka-service:9092
```

### 4. Deploy Application

```bash
# Apply deployment
kubectl apply -f kubernetes/deployment.yml

# Check status
kubectl get pods -l app=json-to-csv-etl

# Check logs
kubectl logs -f deployment/json-to-csv-etl

# Check service
kubectl get svc json-to-csv-etl-service
```

### 5. Configure Horizontal Pod Autoscaling

```yaml
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: json-to-csv-etl-hpa
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: json-to-csv-etl
  minReplicas: 3
  maxReplicas: 10
  metrics:
    - type: Resource
      resource:
        name: cpu
        target:
          type: Utilization
          averageUtilization: 70
    - type: Resource
      resource:
        name: memory
        target:
          type: Utilization
          averageUtilization: 80
```

Apply:
```bash
kubectl apply -f kubernetes/hpa.yml
```

## Production Considerations

### 1. Resource Allocation

**Minimum Requirements per Pod:**
- CPU: 500m (0.5 cores)
- Memory: 512Mi
- Storage: 10Gi (for temporary files)

**Recommended for Production:**
- CPU: 2 cores
- Memory: 4Gi
- Storage: 100Gi (shared NFS/EFS)

### 2. Network Configuration

```yaml
# Network Policy Example
apiVersion: networking.k8s.io/v1
kind: NetworkPolicy
metadata:
  name: etl-app-network-policy
spec:
  podSelector:
    matchLabels:
      app: json-to-csv-etl
  policyTypes:
    - Ingress
    - Egress
  ingress:
    - from:
        - podSelector:
            matchLabels:
              app: ingress-controller
      ports:
        - protocol: TCP
          port: 8080
  egress:
    - to:
        - podSelector:
            matchLabels:
              app: postgres
      ports:
        - protocol: TCP
          port: 5432
    - to:
        - podSelector:
            matchLabels:
              app: kafka
      ports:
        - protocol: TCP
          port: 9092
```

### 3. Security Hardening

```yaml
# Pod Security Policy
apiVersion: policy/v1beta1
kind: PodSecurityPolicy
metadata:
  name: etl-psp
spec:
  privileged: false
  allowPrivilegeEscalation: false
  runAsUser:
    rule: MustRunAsNonRoot
  seLinux:
    rule: RunAsAny
  fsGroup:
    rule: RunAsAny
  volumes:
    - 'configMap'
    - 'secret'
    - 'persistentVolumeClaim'
```

### 4. Persistent Storage

For cloud deployments:

**AWS:**
```yaml
apiVersion: v1
kind: PersistentVolumeClaim
metadata:
  name: etl-output-pvc
spec:
  accessModes:
    - ReadWriteMany
  storageClassName: efs-sc
  resources:
    requests:
      storage: 500Gi
```

**Azure:**
```yaml
storageClassName: azurefile
```

**GCP:**
```yaml
storageClassName: filestore-sc
```

## Monitoring Setup

### 1. Prometheus

```bash
# Add Prometheus annotations to deployment
kubectl annotate deployment json-to-csv-etl \
  prometheus.io/scrape=true \
  prometheus.io/path=/actuator/prometheus \
  prometheus.io/port=8080
```

### 2. Grafana Dashboards

Import dashboards:
1. Spring Boot 2.1 Statistics (ID: 10280)
2. JVM (Micrometer) (ID: 4701)
3. Kafka Consumer Lag (ID: 12460)

### 3. Alerting Rules

```yaml
# prometheus-alerts.yml
groups:
  - name: etl-alerts
    rules:
      - alert: HighErrorRate
        expr: rate(etl_records_failed_total[5m]) > 0.1
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "High ETL error rate"

      - alert: KafkaConsumerLag
        expr: kafka_consumer_lag > 10000
        for: 10m
        labels:
          severity: critical
        annotations:
          summary: "High Kafka consumer lag"
```

## Backup and Recovery

### 1. Database Backups

```bash
# Automated daily backup
kubectl create cronjob postgres-backup \
  --image=postgres:16 \
  --schedule="0 2 * * *" \
  -- /bin/sh -c "pg_dump -h postgres-service -U etluser etldb | gzip > /backups/etldb-$(date +%Y%m%d).sql.gz"
```

### 2. CSV File Backups

```bash
# Sync to S3/GCS/Azure Blob
kubectl create cronjob csv-backup \
  --image=amazon/aws-cli \
  --schedule="0 3 * * *" \
  -- aws s3 sync /app/output s3://your-bucket/etl-output/
```

### 3. Disaster Recovery

**Recovery Steps:**
1. Restore database from backup
2. Redeploy application
3. Reset Kafka consumer offsets if needed:
   ```bash
   kafka-consumer-groups --bootstrap-server kafka:9092 \
     --group json-csv-etl-group \
     --reset-offsets --to-earliest \
     --topic data-extraction-topic \
     --execute
   ```

## Health Checks

```bash
# Application health
curl http://your-app-url/actuator/health

# Database connectivity
kubectl exec -it deployment/json-to-csv-etl -- \
  psql postgresql://etluser:password@postgres:5432/etldb -c "SELECT 1"

# Kafka connectivity
kubectl exec -it deployment/json-to-csv-etl -- \
  kafka-broker-api-versions --bootstrap-server kafka:9092
```

## Rollback Procedure

```bash
# Kubernetes rollback
kubectl rollout undo deployment/json-to-csv-etl

# Docker Compose rollback
docker-compose down
docker-compose -f docker-compose.yml up -d --force-recreate
```

## Performance Optimization

### JVM Tuning
```bash
JAVA_OPTS="-Xms4g -Xmx4g \
  -XX:+UseG1GC \
  -XX:MaxGCPauseMillis=200 \
  -XX:+ParallelRefProcEnabled \
  -XX:+UseStringDeduplication"
```

### Kafka Consumer Tuning
```yaml
spring:
  kafka:
    consumer:
      max-poll-records: 500
      fetch-min-size: 1048576
      fetch-max-wait: 500
    listener:
      concurrency: 6
```

## Maintenance

### Scheduled Maintenance Window

1. **Notify stakeholders**
2. **Scale down replicas:**
   ```bash
   kubectl scale deployment json-to-csv-etl --replicas=0
   ```
3. **Perform maintenance**
4. **Scale up:**
   ```bash
   kubectl scale deployment json-to-csv-etl --replicas=3
   ```
5. **Verify health**

## Support Contacts

- DevOps Team: devops@example.com
- Application Team: app-support@example.com
- On-Call: +1-555-0123
