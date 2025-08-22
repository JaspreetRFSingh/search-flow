package com.searchflow.common.storage;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum StorageType {
    RELATIONAL("relational", "PostgreSQL, MySQL"),
    DOCUMENT("document", "MongoDB, CouchDB"),
    KEY_VALUE("key_value", "Redis, DynamoDB"),
    OBJECT_STORAGE("object_storage", "MinIO, S3"),
    TIME_SERIES("time_series", "ClickHouse, InfluxDB"),
    WIDE_COLUMN("wide_column", "Cassandra, HBase");

    private final String value;
    private final String examples;

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static StorageType fromValue(String value) {
        for (StorageType type : values()) {
            if (type.value.equalsIgnoreCase(value)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown StorageType: " + value);
    }
}
