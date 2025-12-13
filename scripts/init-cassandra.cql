-- SearchFlow Cassandra Initialization
-- Run with: cqlsh -f scripts/init-cassandra.cql

-- Create keyspace
CREATE KEYSPACE IF NOT EXISTS searchflow_traces
WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 1}
AND durable_writes = true;

USE searchflow_traces;

-- Trace spans table
-- Optimized for write-heavy trace ingestion
CREATE TABLE IF NOT EXISTS spans (
    trace_id UUID,
    span_id UUID,
    parent_span_id UUID,
    service text,
    operation text,
    start_time timestamp,
    duration_ms bigint,
    status text,
    host text,
    tags map<text, text>,
    PRIMARY KEY (trace_id, span_id)
) WITH CLUSTERING ORDER BY (span_id ASC)
    AND compaction = {'class': 'TimeWindowCompactionStrategy', 'compaction_window_size': 1, 'compaction_window_unit': 'DAYS'}
    AND default_time_to_live = 2592000;  -- 30 days TTL

-- Index for querying by service
CREATE INDEX IF NOT EXISTS spans_service_idx ON spans (service);

-- Index for querying by operation
CREATE INDEX IF NOT EXISTS spans_operation_idx ON spans (operation);

-- Trace summary table for fast listing
CREATE TABLE IF NOT EXISTS trace_summary (
    trace_id UUID,
    root_service text,
    root_operation text,
    start_time timestamp,
    duration_ms bigint,
    span_count int,
    has_errors boolean,
    PRIMARY KEY (start_time, trace_id)
) WITH CLUSTERING ORDER BY (trace_id ASC)
    AND compaction = {'class': 'TimeWindowCompactionStrategy', 'compaction_window_size': 1, 'compaction_window_unit': 'DAYS'}
    AND default_time_to_live = 2592000;

-- Service dependencies table
CREATE TABLE IF NOT EXISTS service_dependencies (
    from_service text,
    to_service text,
    call_count counter,
    avg_latency_ms double,
    error_count counter,
    PRIMARY KEY (from_service, to_service)
);

-- Log events table
CREATE TABLE IF NOT EXISTS log_events (
    id UUID,
    service text,
    level text,
    message text,
    timestamp timestamp,
    host text,
    trace_id UUID,
    span_id UUID,
    tags map<text, text>,
    PRIMARY KEY (service, timestamp, id)
) WITH CLUSTERING ORDER BY (timestamp DESC, id ASC)
    AND compaction = {'class': 'TimeWindowCompactionStrategy', 'compaction_window_size': 1, 'compaction_window_unit': 'DAYS'}
    AND default_time_to_live = 604800;  -- 7 days TTL

-- Index for querying logs by trace_id
CREATE INDEX IF NOT EXISTS log_events_trace_idx ON log_events (trace_id);

-- Index for querying logs by level
CREATE INDEX IF NOT EXISTS log_events_level_idx ON log_events (level);

-- Alert events table
CREATE TABLE IF NOT EXISTS alert_events (
    id timeuuid,
    alert_type text,
    metric_name text,
    severity text,
    message text,
    current_value double,
    threshold double,
    timestamp timestamp,
    PRIMARY KEY (severity, timestamp, id)
) WITH CLUSTERING ORDER BY (timestamp DESC, id ASC)
    AND default_time_to_live = 7776000;  -- 90 days TTL

-- Service catalog table
CREATE TABLE IF NOT EXISTS service_catalog (
    service_name text PRIMARY KEY,
    version text,
    port int,
    description text,
    team text,
    endpoints map<text, text>,
    metadata map<text, text>,
    updated_at timestamp
);

-- Service health status table
CREATE TABLE IF NOT EXISTS service_health_status (
    service_name text PRIMARY KEY,
    status text,
    details text,
    last_check timestamp,
    consecutive_failures int
);

-- Sample queries (commented out)
-- SELECT * FROM spans WHERE trace_id = <uuid>;
-- SELECT * FROM trace_summary WHERE start_time > toTimestamp(now() - 1h);
-- SELECT * FROM log_events WHERE service = 'search-service' AND timestamp > toTimestamp(now() - 1h);
-- SELECT * FROM alert_events WHERE severity = 'CRITICAL' AND timestamp > toTimestamp(now() - 24h);
