.PHONY: build test clean infra-up infra-down deploy-local docker-build lint format package

# Default target
all: clean build test

# Build all modules
build:
	mvn clean install -DskipTests

# Build without tests (faster)
build-fast:
	mvn clean install -DskipTests -T 1C

# Run tests
test:
	mvn test

# Run tests with coverage
test-coverage:
	mvn verify

# Clean build artifacts
clean:
	mvn clean
	rm -rf target/

# Package all services
package:
	mvn package -DskipTests

# Start infrastructure via Docker Compose
infra-up:
	docker-compose up -d

# Stop infrastructure
infra-down:
	docker-compose down

# Restart infrastructure
infra-restart:
	docker-compose restart

# View infrastructure logs
infra-logs:
	docker-compose logs -f

# Initialize Kafka topics
init-kafka:
	bash scripts/create-kafka-topics.sh

# Initialize ClickHouse tables
init-clickhouse:
	docker exec -i clickhouse clickhouse-client --queries-file scripts/init-clickhouse.sql

# Initialize Cassandra schema
init-cassandra:
	docker exec -i cassandra cqlsh -f scripts/init-cassandra.cql

# Deploy all services locally (requires infra-up first)
deploy-local:
	@echo "Starting Storage Service on port 8081..."
	mvn -pl services/storage-service spring-boot:run &
	@echo "Starting Ingestion Service on port 8082..."
	mvn -pl services/ingestion-service spring-boot:run &
	@echo "Starting Search Service on port 8083..."
	mvn -pl services/search-service spring-boot:run &
	@echo "Starting Observability Service on port 8084..."
	mvn -pl services/observability-service spring-boot:run &
	@echo "Starting API Gateway on port 8080..."
	mvn -pl services/api-gateway spring-boot:run &

# Build Docker images for all services
docker-build:
	docker build -t searchflow/storage-service -f services/storage-service/Dockerfile services/storage-service/
	docker build -t searchflow/ingestion-service -f services/ingestion-service/Dockerfile services/ingestion-service/
	docker build -t searchflow/search-service -f services/search-service/Dockerfile services/search-service/
	docker build -t searchflow/observability-service -f services/observability-service/Dockerfile services/observability-service/
	docker build -t searchflow/api-gateway -f services/api-gateway/Dockerfile services/api-gateway/

# Push Docker images
docker-push:
	docker push searchflow/storage-service
	docker push searchflow/ingestion-service
	docker push searchflow/search-service
	docker push searchflow/observability-service
	docker push searchflow/api-gateway

# Run linting (Spotless check)
lint:
	mvn spotless:check

# Format code (Spotless apply)
format:
	mvn spotless:apply

# Run static analysis
analyze:
	mvn checkstyle:check pmd:check

# Generate dependency tree
deps:
	mvn dependency:tree

# Check for dependency updates
deps-update:
	mvn versions:display-dependency-updates

# Full clean build with tests and linting
ci: clean lint test package

# Help
help:
	@echo "SearchFlow Makefile Targets:"
	@echo "  build          - Build all modules"
	@echo "  build-fast     - Build without tests (parallel)"
	@echo "  test           - Run all tests"
	@echo "  test-coverage  - Run tests with coverage"
	@echo "  clean          - Clean build artifacts"
	@echo "  package        - Package all services"
	@echo "  infra-up       - Start infrastructure"
	@echo "  infra-down     - Stop infrastructure"
	@echo "  infra-restart  - Restart infrastructure"
	@echo "  infra-logs     - View infrastructure logs"
	@echo "  init-kafka     - Initialize Kafka topics"
	@echo "  init-clickhouse - Initialize ClickHouse tables"
	@echo "  init-cassandra - Initialize Cassandra schema"
	@echo "  deploy-local   - Deploy services locally"
	@echo "  docker-build   - Build Docker images"
	@echo "  docker-push    - Push Docker images"
	@echo "  lint           - Run Spotless check"
	@echo "  format         - Format code with Spotless"
	@echo "  analyze        - Run static analysis"
	@echo "  deps           - Show dependency tree"
	@echo "  deps-update    - Check for dependency updates"
	@echo "  ci             - Full CI pipeline"
	@echo "  help           - Show this help"
