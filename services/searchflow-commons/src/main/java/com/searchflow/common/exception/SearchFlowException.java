package com.searchflow.common.exception;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.time.Instant;

@Getter
public class SearchFlowException extends RuntimeException {

    private final ErrorCode errorCode;
    private final HttpStatus httpStatus;
    private final String requestId;
    private final Instant timestamp;
    private final String path;

    public SearchFlowException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatus = errorCode.getHttpStatus();
        this.requestId = null;
        this.timestamp = Instant.now();
        this.path = null;
    }

    public SearchFlowException(ErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.httpStatus = errorCode.getHttpStatus();
        this.requestId = null;
        this.timestamp = Instant.now();
        this.path = null;
    }

    public SearchFlowException(ErrorCode errorCode, String message, String requestId, String path) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatus = errorCode.getHttpStatus();
        this.requestId = requestId;
        this.timestamp = Instant.now();
        this.path = path;
    }

    public ErrorResponse toErrorResponse() {
        return ErrorResponse.builder()
                .errorCode(errorCode.getCode())
                .errorName(errorCode.name())
                .message(getMessage())
                .httpStatus(httpStatus.value())
                .requestId(requestId)
                .path(path)
                .timestamp(timestamp)
                .build();
    }

    @Getter
    public enum ErrorCode {
        DOCUMENT_NOT_FOUND("DOC_001", HttpStatus.NOT_FOUND),
        DOCUMENT_ALREADY_EXISTS("DOC_002", HttpStatus.CONFLICT),
        DOCUMENT_PROCESSING_FAILED("DOC_003", HttpStatus.UNPROCESSABLE_ENTITY),
        INVALID_DOCUMENT("DOC_004", HttpStatus.BAD_REQUEST),
        SEARCH_FAILED("SRCH_001", HttpStatus.INTERNAL_SERVER_ERROR),
        INDEX_NOT_FOUND("SRCH_002", HttpStatus.NOT_FOUND),
        QUERY_PARSING_ERROR("SRCH_003", HttpStatus.BAD_REQUEST),
        STORAGE_UNAVAILABLE("STOR_001", HttpStatus.SERVICE_UNAVAILABLE),
        STORAGE_TIMEOUT("STOR_002", HttpStatus.GATEWAY_TIMEOUT),
        KAFKA_PRODUCER_ERROR("KFK_001", HttpStatus.INTERNAL_SERVER_ERROR),
        KAFKA_CONSUMER_ERROR("KFK_002", HttpStatus.INTERNAL_SERVER_ERROR),
        TELEMETRY_INGESTION_FAILED("TEL_001", HttpStatus.INTERNAL_SERVER_ERROR),
        ANOMALY_DETECTION_ERROR("TEL_002", HttpStatus.INTERNAL_SERVER_ERROR),
        RATE_LIMIT_EXCEEDED("GW_001", HttpStatus.TOO_MANY_REQUESTS),
        UNAUTHORIZED("AUTH_001", HttpStatus.UNAUTHORIZED),
        FORBIDDEN("AUTH_002", HttpStatus.FORBIDDEN),
        INTERNAL_ERROR("INT_001", HttpStatus.INTERNAL_SERVER_ERROR),
        SERVICE_UNAVAILABLE("INT_002", HttpStatus.SERVICE_UNAVAILABLE);

        private final String code;
        private final HttpStatus httpStatus;

        ErrorCode(String code, HttpStatus httpStatus) {
            this.code = code;
            this.httpStatus = httpStatus;
        }

        @JsonValue
        public String getCode() {
            return code;
        }

        @JsonCreator
        public static ErrorCode fromCode(String code) {
            for (ErrorCode errorCode : values()) {
                if (errorCode.code.equals(code)) {
                    return errorCode;
                }
            }
            return INTERNAL_ERROR;
        }
    }

    @Getter
    @lombok.Builder
    public static class ErrorResponse {
        private final String errorCode;
        private final String errorName;
        private final String message;
        private final int httpStatus;
        private final String requestId;
        private final String path;
        private final Instant timestamp;
    }
}
