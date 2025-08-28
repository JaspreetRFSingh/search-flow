package com.searchflow.common.exception;

import com.searchflow.common.exception.SearchFlowException.ErrorCode;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.Instant;
import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(SearchFlowException.class)
    public ResponseEntity<SearchFlowException.ErrorResponse> handleSearchFlowException(SearchFlowException ex) {
        log.error("SearchFlowException: code={}, message={}", ex.getErrorCode().getCode(), ex.getMessage());
        return ResponseEntity
                .status(ex.getHttpStatus())
                .body(ex.toErrorResponse());
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<SearchFlowException.ErrorResponse> handleConstraintViolation(ConstraintViolationException ex) {
        String message = ex.getConstraintViolations().stream()
                .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                .collect(Collectors.joining(", "));

        log.error("ConstraintViolation: {}", message);

        SearchFlowException.ErrorResponse response = SearchFlowException.ErrorResponse.builder()
                .errorCode(ErrorCode.INVALID_DOCUMENT.getCode())
                .errorName(ErrorCode.INVALID_DOCUMENT.name())
                .message(message)
                .httpStatus(HttpStatus.BAD_REQUEST.value())
                .timestamp(Instant.now())
                .build();

        return ResponseEntity.badRequest().body(response);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<SearchFlowException.ErrorResponse> handleHttpMessageNotReadable(HttpMessageNotReadableException ex) {
        log.error("HttpMessageNotReadable: {}", ex.getMessage());

        SearchFlowException.ErrorResponse response = SearchFlowException.ErrorResponse.builder()
                .errorCode(ErrorCode.QUERY_PARSING_ERROR.getCode())
                .errorName(ErrorCode.QUERY_PARSING_ERROR.name())
                .message("Malformed request body: " + ex.getMostSpecificCause().getMessage())
                .httpStatus(HttpStatus.BAD_REQUEST.value())
                .timestamp(Instant.now())
                .build();

        return ResponseEntity.badRequest().body(response);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<SearchFlowException.ErrorResponse> handleMissingParams(MissingServletRequestParameterException ex) {
        log.error("Missing parameter: {}", ex.getParameterName());

        SearchFlowException.ErrorResponse response = SearchFlowException.ErrorResponse.builder()
                .errorCode(ErrorCode.QUERY_PARSING_ERROR.getCode())
                .errorName(ErrorCode.QUERY_PARSING_ERROR.name())
                .message("Missing required parameter: " + ex.getParameterName())
                .httpStatus(HttpStatus.BAD_REQUEST.value())
                .timestamp(Instant.now())
                .build();

        return ResponseEntity.badRequest().body(response);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<SearchFlowException.ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        log.error("Type mismatch: parameter={}, value={}", ex.getName(), ex.getValue());

        SearchFlowException.ErrorResponse response = SearchFlowException.ErrorResponse.builder()
                .errorCode(ErrorCode.QUERY_PARSING_ERROR.getCode())
                .errorName(ErrorCode.QUERY_PARSING_ERROR.name())
                .message("Invalid value for parameter: " + ex.getName())
                .httpStatus(HttpStatus.BAD_REQUEST.value())
                .timestamp(Instant.now())
                .build();

        return ResponseEntity.badRequest().body(response);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<SearchFlowException.ErrorResponse> handleNoResourceFound(NoResourceFoundException ex) {
        SearchFlowException.ErrorResponse response = SearchFlowException.ErrorResponse.builder()
                .errorCode(ErrorCode.DOCUMENT_NOT_FOUND.getCode())
                .errorName(ErrorCode.DOCUMENT_NOT_FOUND.name())
                .message("Resource not found: " + ex.getResourcePath())
                .httpStatus(HttpStatus.NOT_FOUND.value())
                .timestamp(Instant.now())
                .build();

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<SearchFlowException.ErrorResponse> handleGenericException(Exception ex) {
        log.error("Unexpected error: {}", ex.getMessage(), ex);

        SearchFlowException.ErrorResponse response = SearchFlowException.ErrorResponse.builder()
                .errorCode(ErrorCode.INTERNAL_ERROR.getCode())
                .errorName(ErrorCode.INTERNAL_ERROR.name())
                .message("An unexpected error occurred")
                .httpStatus(HttpStatus.INTERNAL_SERVER_ERROR.value())
                .timestamp(Instant.now())
                .build();

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }
}
