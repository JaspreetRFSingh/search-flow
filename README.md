# SearchFlow - Distributed Document Search Platform

A high-performance, distributed document search platform with built-in observability, built on Spring Boot 3.3 and Java 21.

## Architecture: The Three Pillars

SearchFlow is designed around three core pillars:

### 1. **Ingestion** - Document Processing Pipeline
- Multi-format document parsing via Apache Tika
- Async event-driven processing via Apache Kafka
- Scalable horizontal ingestion workers
- Support for PDF, DOCX, TXT, HTML, and more

### 2. **Search** - Query Engine
- Full-text search powered by Elasticsearch
- gRPC + REST dual API
- Faceted search, highlighting, pagination
- Relevance tuning with configurable boost factors

### 3. **Observability** - Telemetry & Monitoring
- Metrics, traces, and logs collection via Kafka
- Time-series storage in ClickHouse
- Distributed trace storage in Cassandra
- Anomaly detection with z-score analysis
- Service catalog with dependency graphs

## Tech Stack

| Component          | Technology                  | Purpose                          |
|--------------------|-----------------------------|----------------------------------|
| Runtime            | Java 21 (LTS)              | Core language                    |
| Framework          | Spring Boot 3.3.4          | Application framework           |
| Cloud Gateway      | Spring Cloud Gateway       | API Gateway                      |
| Message Broker     | Apache Kafka 3.8           | Event streaming                  |
| Search Engine      | Elasticsearch 8.x          | Full-text search                 |
| Relational DB      | PostgreSQL 16              | Document metadata storage        |
| Document DB        | MongoDB 7.x                | Flexible document storage        |
| Cache              | Redis 7.x                  | Caching, counters, rate limiting |
| Object Storage     | MinIO                      | Binary/large file storage        |
| Time-Series DB     | ClickHouse                 | Metrics storage                  |
| Wide-Column DB     | Cassandra 4.x              | Distributed trace storage        |
| RPC                | gRPC + Protobuf            | High-performance service calls   |
| Document Parsing   | Apache Tika 2.9            | Multi-format text extraction     |
| Resilience         | Resilience4j               | Circuit breakers, rate limiting  |
| Telemetry          | Micrometer                 | Metrics collection               |
| Build Tool         | Maven                      | Dependency management            |
| Containerization   | Docker + Docker Compose    | Local development                |
| Orchestration      | Kubernetes                 | Production deployment            |
| Infrastructure     | Terraform                  | IaC provisioning                 |
| CI/CD              | GitHub Actions             | Automated pipelines              |

## Getting Started

### Prerequisites
- Java 21+
- Maven 3.9+
- Docker & Docker Compose
- Make (optional, for Makefile targets)

### Quick Start

```bash
# Clone the repository
git clone https://github.com/your-org/searchflow.git
cd searchflow

# Build all modules
make build

# Start infrastructure
make infra-up

# Run services locally
make deploy-local

# Run tests
make test

# Stop infrastructure
make infra-down
```

### Docker Compose

Start all infrastructure services:

```bash
docker-compose up -d
```

This starts: Kafka, Elasticsearch, PostgreSQL, MongoDB, Redis, MinIO, ClickHouse, and Cassandra.

### Build Individual Services

```bash
# Build storage service
mvn -pl services/storage-service -am clean package

# Build search service
mvn -pl services/search-service -am clean package

# Build ingestion service
mvn -pl services/ingestion-service -am clean package

# Build observability service
mvn -pl services/observability-service -am clean package

# Build API gateway
mvn -pl services/api-gateway -am clean package
```

## Project Structure

```
searchflow/
├── pom.xml                          # Parent POM
├── docker-compose.yml               # Local infrastructure
├── Makefile                         # Build automation
├── services/
│   ├── searchflow-commons/          # Shared models, interfaces, utilities
│   ├── storage-service/             # Unified storage abstraction layer
│   ├── ingestion-service/           # Document ingestion with Kafka
│   ├── search-service/              # Elasticsearch query engine (REST + gRPC)
│   ├── observability-service/       # Telemetry pipeline & anomaly detection
│   └── api-gateway/                 # Spring Cloud Gateway
├── infrastructure/
│   ├── terraform/                   # IaC modules (EKS, MSK, ES, etc.)
│   └── k8s/                         # Kubernetes manifests
├── ci/
│   └── workflows/                   # GitHub Actions CI/CD
├── docs/                            # Architecture documentation
└── scripts/                         # Initialization scripts
```

## Service Ports

| Service               | Port  | Protocol |
|-----------------------|-------|----------|
| API Gateway           | 8080  | HTTP     |
| Storage Service       | 8081  | HTTP     |
| Ingestion Service     | 8082  | HTTP     |
| Search Service (REST) | 8083  | HTTP     |
| Search Service (gRPC) | 9083  | gRPC     |
| Observability Service | 8084  | HTTP     |

## API Endpoints

### Storage Service
- `POST /api/v1/documents` - Create document
- `GET /api/v1/documents/{id}` - Get document
- `PUT /api/v1/documents/{id}` - Update document
- `DELETE /api/v1/documents/{id}` - Delete document

### Ingestion Service
- `POST /api/v1/ingest` - Ingest single document
- `POST /api/v1/ingest/file` - Upload and ingest file
- `POST /api/v1/ingest/batch` - Batch ingest documents

### Search Service
- `POST /api/v1/search` - Search documents
- `GET /api/v1/search/health` - Health check

### Observability Service
- `POST /api/v1/telemetry/metrics` - Ingest metrics
- `POST /api/v1/telemetry/traces` - Ingest traces
- `POST /api/v1/telemetry/logs` - Ingest logs
- `GET /api/v1/telemetry/query` - Query telemetry data

## License

MIT License
