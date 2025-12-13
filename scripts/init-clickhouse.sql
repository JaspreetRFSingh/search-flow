-- SearchFlow ClickHouse Initialization
-- Run with: clickhouse-client --queries-file scripts/init-clickhouse.sql

-- Create database
CREATE DATABASE IF NOT EXISTS searchflow_metrics;

USE searchflow_metrics;

-- Metrics table for time-series data
CREATE TABLE IF NOT EXISTS metrics (
    name String,
    type LowCardinality(String),
    value Float64,
    timestamp DateTime64(3),
    service LowCardinality(String),
    host LowCardinality(String),
    environment LowCardinality(String),
    region LowCardinality(String),
    labels Map(String, String)
) ENGINE = MergeTree()
PARTITION BY toYYYYMMDD(timestamp)
ORDER BY (service, name, timestamp)
TTL timestamp + INTERVAL 30 DAY
SETTINGS index_granularity = 8192;

-- Materialized view for 1-minute aggregations
CREATE TABLE IF NOT EXISTS metrics_1m (
    name String,
    type LowCardinality(String),
    service LowCardinality(String),
    host LowCardinality(String),
    timestamp DateTime,
    avg_value Float64,
    max_value Float64,
    min_value Float64,
    count UInt64
) ENGINE = SummingMergeTree()
PARTITION BY toYYYYMMDD(timestamp)
ORDER BY (service, name, timestamp);

-- Materialized view for 5-minute aggregations
CREATE TABLE IF NOT EXISTS metrics_5m (
    name String,
    type LowCardinality(String),
    service LowCardinality(String),
    host LowCardinality(String),
    timestamp DateTime,
    avg_value Float64,
    max_value Float64,
    min_value Float64,
    count UInt64
) ENGINE = SummingMergeTree()
PARTITION BY toYYYYMMDD(timestamp)
ORDER BY (service, name, timestamp);

-- Request latency histogram buckets
CREATE TABLE IF NOT EXISTS latency_histogram (
    service LowCardinality(String),
    endpoint LowCardinality(String),
    method LowCardinality(String),
    le Float64,
    count UInt64,
    timestamp DateTime
) ENGINE = SummingMergeTree()
PARTITION BY toYYYYMMDD(timestamp)
ORDER BY (service, endpoint, method, le, timestamp);

-- Error counts per service
CREATE TABLE IF NOT EXISTS error_counts (
    service LowCardinality(String),
    error_type LowCardinality(String),
    error_code String,
    count UInt64,
    timestamp DateTime
) ENGINE = SummingMergeTree()
PARTITION BY toYYYYMMDD(timestamp)
ORDER BY (service, error_type, timestamp);

-- Service health status
CREATE TABLE IF NOT EXISTS service_health (
    service LowCardinality(String),
    status LowCardinality(String),
    details String,
    timestamp DateTime64(3)
) ENGINE = MergeTree()
PARTITION BY toYYYYMMDD(timestamp)
ORDER BY (service, timestamp);

-- Create views for common queries
CREATE VIEW IF NOT EXISTS metrics_latest AS
SELECT
    name,
    type,
    service,
    host,
    argMax(value, timestamp) as latest_value,
    max(timestamp) as latest_timestamp
FROM metrics
GROUP BY name, type, service, host;

CREATE VIEW IF NOT EXISTS service_error_rates AS
SELECT
    service,
    sum(count) as total_errors,
    max(timestamp) as last_updated
FROM error_counts
GROUP BY service
ORDER BY total_errors DESC;

-- Sample queries (commented out)
-- SELECT name, avg(value) FROM metrics WHERE service = 'search-service' AND timestamp > now() - INTERVAL 1 HOUR GROUP BY name;
-- SELECT service, sum(count) FROM error_counts WHERE timestamp > now() - INTERVAL 1 HOUR GROUP BY service;
-- SELECT * FROM metrics_latest WHERE service = 'api-gateway';
