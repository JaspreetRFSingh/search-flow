#!/bin/bash
# Create Kafka topics for SearchFlow
# Usage: ./scripts/create-kafka-topics.sh

set -e

KAFKA_BOOTSTRAP_SERVER="${KAFKA_BOOTSTRAP_SERVER:-localhost:9093}"
REPLICATION_FACTOR="${REPLICATION_FACTOR:-1}"
PARTITIONS="${PARTITIONS:-6}"

echo "Creating Kafka topics on ${KAFKA_BOOTSTRAP_SERVER}..."

# Document processing topics
echo "Creating topic: document-ingestion"
kafka-topics.sh --bootstrap-server "${KAFKA_BOOTSTRAP_SERVER}" \
    --create --if-not-exists \
    --topic document-ingestion \
    --partitions "${PARTITIONS}" \
    --replication-factor "${REPLICATION_FACTOR}" \
    --config retention.ms=604800000 \
    --config cleanup.policy=delete

echo "Creating topic: document-indexing"
kafka-topics.sh --bootstrap-server "${KAFKA_BOOTSTRAP_SERVER}" \
    --create --if-not-exists \
    --topic document-indexing \
    --partitions "${PARTITIONS}" \
    --replication-factor "${REPLICATION_FACTOR}" \
    --config retention.ms=604800000 \
    --config cleanup.policy=delete

# Telemetry topics
echo "Creating topic: telemetry-metrics"
kafka-topics.sh --bootstrap-server "${KAFKA_BOOTSTRAP_SERVER}" \
    --create --if-not-exists \
    --topic telemetry-metrics \
    --partitions "${PARTITIONS}" \
    --replication-factor "${REPLICATION_FACTOR}" \
    --config retention.ms=259200000 \
    --config cleanup.policy=delete

echo "Creating topic: telemetry-traces"
kafka-topics.sh --bootstrap-server "${KAFKA_BOOTSTRAP_SERVER}" \
    --create --if-not-exists \
    --topic telemetry-traces \
    --partitions "${PARTITIONS}" \
    --replication-factor "${REPLICATION_FACTOR}" \
    --config retention.ms=259200000 \
    --config cleanup.policy=delete

echo "Creating topic: telemetry-logs"
kafka-topics.sh --bootstrap-server "${KAFKA_BOOTSTRAP_SERVER}" \
    --create --if-not-exists \
    --topic telemetry-logs \
    --partitions "${PARTITIONS}" \
    --replication-factor "${REPLICATION_FACTOR}" \
    --config retention.ms=604800000 \
    --config cleanup.policy=delete

# Dead letter topics
echo "Creating topic: document-ingestion-dlq"
kafka-topics.sh --bootstrap-server "${KAFKA_BOOTSTRAP_SERVER}" \
    --create --if-not-exists \
    --topic document-ingestion-dlq \
    --partitions 3 \
    --replication-factor "${REPLICATION_FACTOR}" \
    --config retention.ms=2592000000 \
    --config cleanup.policy=delete

echo "Creating topic: document-indexing-dlq"
kafka-topics.sh --bootstrap-server "${KAFKA_BOOTSTRAP_SERVER}" \
    --create --if-not-exists \
    --topic document-indexing-dlq \
    --partitions 3 \
    --replication-factor "${REPLICATION_FACTOR}" \
    --config retention.ms=2592000000 \
    --config cleanup.policy=delete

echo ""
echo "Listing all topics:"
kafka-topics.sh --bootstrap-server "${KAFKA_BOOTSTRAP_SERVER}" --list

echo ""
echo "Kafka topics created successfully!"
