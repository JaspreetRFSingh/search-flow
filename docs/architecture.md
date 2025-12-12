# Architecture Decision Records

## Overview

This document captures the key architectural decisions for SearchFlow, a distributed document search platform with built-in observability.

## System Architecture

### High-Level Design

SearchFlow follows a microservices architecture with six core services communicating through a combination of synchronous REST/gRPC calls and asynchronous event streaming via Apache Kafka.

```
                    ┌─────────────────┐
                    │   API Gateway   │
                    │   (Port 8080)   │
                    └────────┬────────┘
                             │
              ┌──────────────┼──────────────┐
              │              │              │
     ┌────────▼────┐  ┌─────▼──────┐  ┌───▼──────────┐
     │   Storage   │  │ Ingestion  │  │    Search    │
     │   Service   │  │  Service   │  │   Service    │
     │  (8081)     │  │  (8082)    │  │  (8083/9083) │
     └──────┬──────┘  └─────┬──────┘  └──────┬───────┘
            │               │                 │
            └───────────────┼─────────────────┘
                            │
                    ┌───────▼────────┐
                    │     Kafka      │
                    │  Event Bus     │
                    └───────┬────────┘
                            │
                    ┌───────▼────────────┐
                    │  Observability     │
                    │    Service         │
                    │   (8084)           │
                    └────────────────────┘
```

### Three-Pillar Architecture

#### Pillar 1: Ingestion
- **Purpose**: Accept, parse, and queue documents for processing
- **Key Technologies**: Apache Tika, Spring Kafka
- **Data Flow**: REST API -> Tika Parser -> Kafka Topic
- **Scaling**: Horizontal scaling via Kafka consumer groups

#### Pillar 2: Search
- **Purpose**: Index and query documents with full-text search
- **Key Technologies**: Elasticsearch, gRPC
- **Data Flow**: Kafka Consumer -> ES Index -> Query Engine -> REST/gRPC Response
- **Scaling**: Read replicas, index sharding

#### Pillar 3: Observability
- **Purpose**: Collect, store, and analyze telemetry data
- **Key Technologies**: ClickHouse (metrics), Cassandra (traces), Kafka (transport)
- **Data Flow**: Services -> Kafka -> Processing -> Time-series/Wide-column stores
- **Features**: Anomaly detection, alerting, service catalog

## Key Decisions

### ADR-001: Multi-Database Storage Strategy

**Context**: Different data types have different access patterns and consistency requirements.

**Decision**: Use purpose-built databases:
- PostgreSQL for structured document metadata (ACID transactions, complex queries)
- MongoDB for flexible document storage (schema evolution, nested data)
- Redis for caching and rate limiting (sub-millisecond latency)
- MinIO for binary/large object storage (S3-compatible, self-hosted)
- ClickHouse for metrics time-series data (columnar, fast aggregations)
- Cassandra for distributed trace storage (high write throughput, linear scalability)

**Consequences**:
- Pros: Optimal performance for each use case, horizontal scalability
- Cons: Operational complexity, multiple backup strategies

### ADR-002: Event-Driven Architecture with Kafka

**Context**: Services need to communicate asynchronously for document processing pipelines.

**Decision**: Use Apache Kafka as the central event bus with the following topics:
- `document-ingestion`: New document submission events
- `document-indexing`: Processed documents ready for indexing
- `telemetry-metrics`: Metric data points
- `telemetry-traces`: Distributed trace spans
- `telemetry-logs`: Application log events

**Consequences**:
- Pros: Loose coupling, replayability, backpressure handling
- Cons: Eventual consistency, operational overhead

### ADR-003: Dual API Protocol (REST + gRPC)

**Context**: Different clients have different performance and compatibility requirements.

**Decision**: Expose search functionality via both REST (for web clients, simplicity) and gRPC (for service-to-service, performance).

**Consequences**:
- Pros: Maximum compatibility, optimal performance for internal calls
- Cons: Dual maintenance, protobuf code generation

### ADR-004: Tenant-Based Index Isolation

**Context**: Multi-tenant system requires data isolation between tenants.

**Decision**: Use separate Elasticsearch indices per tenant (`searchflow-{tenantId}-documents`) rather than a shared index with tenant filtering.

**Consequences**:
- Pros: Strong isolation, independent scaling per tenant, easier data deletion
- Cons: Index management overhead, potential for many small indices

### ADR-005: Anomaly Detection with Z-Score

**Context**: Need automated detection of unusual metric patterns.

**Decision**: Implement z-score based anomaly detection with configurable thresholds and window sizes per metric type.

**Algorithm**:
1. Maintain rolling window of metric values (default: 100 points)
2. Calculate moving average and standard deviation
3. Flag anomalies where |z-score| > threshold (default: 3.0)
4. Cross-validate with percentage deviation from moving average (>20%)

**Consequences**:
- Pros: Simple, effective for most patterns, low false-positive rate
- Cons: Requires sufficient history, may miss novel anomaly patterns

### ADR-006: Circuit Breaker Pattern

**Context**: Service failures should not cascade through the system.

**Decision**: Implement Resilience4j circuit breakers at the API Gateway level for each downstream service.

**Configuration**:
- Sliding window: 10 requests
- Minimum calls: 5
- Failure threshold: 50%
- Open state duration: 30 seconds
- Half-open permitted calls: 3

**Consequences**:
- Pros: Graceful degradation, automatic recovery
- Cons: Added latency for fallback paths

### ADR-007: Infrastructure as Code with Terraform

**Context**: Need reproducible, version-controlled infrastructure.

**Decision**: Use Terraform with modular structure for all cloud resources.

**Module Structure**:
- `modules/kubernetes`: EKS cluster with node groups
- `modules/kafka`: MSK cluster configuration
- `modules/elasticsearch`: OpenSearch domain
- `modules/postgres`: RDS PostgreSQL instance
- `modules/redis`: ElastiCache Redis cluster
- `modules/monitoring`: CloudWatch dashboards and alarms

**Consequences**:
- Pros: Reproducible environments, version control, peer review
- Cons: Learning curve, state management

## Technology Stack Justification

| Technology | Why Chosen | Alternatives Considered |
|------------|-----------|----------------------|
| Spring Boot 3.3 | Mature ecosystem, team expertise | Quarkus, Micronaut |
| Java 21 | LTS, virtual threads, pattern matching | Java 17, Kotlin |
| Elasticsearch | Best-in-class full-text search | OpenSearch, Solr |
| Kafka | Industry standard event streaming | Pulsar, RabbitMQ |
| ClickHouse | Fast time-series aggregations | TimescaleDB, InfluxDB |
| Cassandra | Linear write scalability | ScyllaDB, DynamoDB |
| MinIO | S3-compatible, self-hosted | Ceph, Swift |

## Deployment Strategy

### Local Development
- Docker Compose for all infrastructure dependencies
- Spring Boot devtools for hot reload
- Testcontainers for integration tests

### Staging
- Kubernetes cluster (EKS)
- Mirrors production configuration at smaller scale
- Automated deployment on main branch merge

### Production
- Multi-AZ EKS cluster
- Canary deployments for new versions
- Automated rollback on failure detection
- Horizontal Pod Autoscaling based on CPU/memory

## Security Considerations

- All inter-service communication via mTLS (service mesh)
- Secrets managed via Kubernetes Secrets + external vault
- API Gateway rate limiting per client
- Tenant isolation at storage layer
- Audit logging for all data access
