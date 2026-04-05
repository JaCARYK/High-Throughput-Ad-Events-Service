# High Throughput Ad Events Service

**A simulated Publisher Ads & Monetization platform backend** that ingests and aggregates ad impression and click events at scale — modeling patterns used in production ad serving systems.

> *"At scale, the hard part is backpressure and bottlenecks — you need good metrics, predictable latency, and safe failure behavior."*

---

## What This Project Demonstrates

| Skill | Implementation |
|-------|---------------|
| **High-throughput Java** | Async event ingestion with lock-free data structures (ConcurrentLinkedQueue, LongAdder) |
| **Spring Boot** | REST API, dependency injection, actuator metrics, scheduled tasks |
| **Performance Engineering** | JMeter step-load tests (50 → 500 → 5000 concurrent users), p95 latency tracking |
| **Google BigQuery** | Batch export with partitioned + clustered table design for sub-3s analytics |
| **Docker** | Multi-stage build (build → runtime), JVM container tuning |
| **Kubernetes** | Deployment, Service, HPA (auto-scales 2→10 pods based on CPU) |
| **CI/CD** | Jenkinsfile with build → test → load test → containerize → deploy pipeline |
| **Observability** | Micrometer → Prometheus metrics with p50/p95/p99 latency histograms |
| **Backpressure** | HTTP 429 rate limiting with graceful degradation under load |

---

## Quick Start

### Option 1: Vercel Link


### Option 2: Run with Gradle
```bash
# Requires Java 17+
./gradlew bootRun

# Open dashboard: http://localhost:8080
```

### Option 3: Run with Docker
```bash
docker build -t ad-events-service .
docker run -p 8080:8080 ad-events-service

# Open dashboard: http://localhost:8080
```

### Option 4: Docker Compose
```bash
docker-compose up

# Open dashboard: http://localhost:8080
```

---

## Using the Dashboard

1. **Open** `http://localhost:8080` in your browser
2. **Click "Start Simulation"** — generates 200 events/sec with realistic publisher data
3. **Watch the Live Dashboard** tab — metrics update every 2 seconds
4. **Browse the Architecture tab** — annotated design decisions explaining every choice
5. **Check the API Reference** tab — try the curl commands
6. **Follow the How To Use** tab — step-by-step walkthrough

---

## Architecture Overview

```
┌──────────┐     ┌───────────────┐     ┌─────────────────┐
│  Game     │     │  Backpressure │     │  Event          │
│  Client   │────▶│  Filter       │────▶│  Controller     │
│           │     │  (429 safety) │     │  (REST API)     │
└──────────┘     └───────────────┘     └────────┬────────┘
                                                │ HTTP 202
                                       ┌────────┴─────────┐
                                       │  Event Ingestion  │
                                       │  (Async + Queue)  │
                                       └──┬──────┬──────┬──┘
                                          │      │      │
                               ┌──────────┘      │      └──────────┐
                               ▼                 ▼                 ▼
                    ┌──────────────┐  ┌──────────────┐  ┌──────────────┐
                    │ Aggregation  │  │ BigQuery      │  │ Prometheus   │
                    │ (in-memory)  │  │ Export (30s)  │  │ Metrics      │
                    └──────┬───────┘  └──────┬───────┘  └──────────────┘
                           │                 │
                           ▼                 ▼
                    ┌──────────────┐  ┌──────────────┐
                    │  Dashboard   │  │  BigQuery     │
                    │  (this UI)   │  │  Analytics    │
                    └──────────────┘  └──────────────┘
```

---

## API Endpoints

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/api/v1/events` | Ingest single event → 202 Accepted |
| `POST` | `/api/v1/events/batch` | Ingest batch of events → 202 Accepted |
| `GET` | `/api/v1/events/health` | Health check (K8s probes use this) |
| `GET` | `/api/v1/metrics` | Full metrics snapshot (dashboard polls this) |
| `GET` | `/api/v1/metrics/ctr` | CTR summary |
| `GET` | `/api/v1/metrics/export` | BigQuery export stats |
| `GET` | `/actuator/prometheus` | Prometheus metrics endpoint |
| `POST` | `/api/v1/simulator/start` | Start demo event generator |
| `POST` | `/api/v1/simulator/stop` | Stop demo event generator |

### Example: Send an Event
```bash
curl -X POST http://localhost:8080/api/v1/events \
  -H "Content-Type: application/json" \
  -d '{
    "eventId": "evt-001",
    "eventType": "IMPRESSION",
    "publisherId": "pub-halo",
    "adUnitId": "ad-banner-top",
    "sessionId": "session-xyz",
    "timestamp": 1704067200000
  }'
```

---

## Project Structure

```
├── build.gradle                    # Dependencies & build config
├── Dockerfile                      # Multi-stage build
├── docker-compose.yml              # Local dev environment
├── Jenkinsfile                     # CI/CD pipeline
├── k8s/
│   ├── deployment.yaml             # Pod spec with probes & resource limits
│   ├── service.yaml                # Load balancer
│   └── hpa.yaml                    # Auto-scale 2→10 pods
├── jmeter/
│   └── ad-events-load-test.jmx    # Step load test plan
├── src/main/java/.../
│   ├── config/AsyncConfig          # Thread pool (backpressure at capacity)
│   ├── config/BigQueryConfig       # BQ connection settings
│   ├── controller/EventController  # Event ingestion REST API
│   ├── controller/MetricsController# Metrics/CTR endpoints
│   ├── controller/SimulatorController # Demo event generator
│   ├── model/AdEvent               # Immutable event record
│   ├── model/EventType             # IMPRESSION | CLICK
│   ├── model/AggregatedMetrics     # Metrics snapshot
│   ├── service/EventIngestionService    # Hot path: accept → buffer → process
│   ├── service/EventAggregationService  # Real-time CTR calculation
│   ├── service/BigQueryExportService    # Batch export every 30s
│   ├── service/ThroughputMonitorService # Events/sec + p95 computation
│   └── middleware/BackpressureFilter    # HTTP 429 under overload
└── src/main/resources/
    ├── application.yml             # Server & BQ configuration
    ├── bigquery/schema.json        # BigQuery table schema
    ├── bigquery/create-table.sql   # DDL with partition/cluster
    └── static/                     # monitoring dashboard
```

---

## Tech Stack

- **Java 17** + **Spring Boot 3.2**
- **Google BigQuery** (serverless analytics)
- **Docker** (multi-stage containerization)
- **Kubernetes** (orchestration + auto-scaling)
- **JMeter** (performance engineering)
- **Micrometer + Prometheus** (metrics & monitoring)
- **Jenkins** (CI/CD pipeline)
- **Gradle** (build tool)

---

## Running JMeter Load Tests

```bash
# GUI mode (see results visually)
jmeter -t jmeter/ad-events-load-test.jmx

# CLI mode (for CI/CD — generates HTML report)
jmeter -n -t jmeter/ad-events-load-test.jmx \
  -l results.jtl -e -o report/
```

The test plan runs 3 steps:
1. **50 users** for 60s (warm-up)
2. **500 users** for 120s (sustained load)
3. **5000 users** for 180s (stress test — find the breaking point)

---

## Deploying to Kubernetes

```bash
# Build & push Docker image
docker build -t your-registry/ad-events-service:1.0.0 .
docker push your-registry/ad-events-service:1.0.0

# Deploy
kubectl apply -f k8s/

# Monitor
kubectl get pods -n ad-events -w
kubectl get hpa -n ad-events
```

---

*Built as a portfolio project demonstrating high-throughput ad platform engineering.*
