package com.aitestgen.exception;

import com.aitestgen.model.ApiErrorResponse;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Centralized exception handler for REST endpoints, translating validation, configuration,
 * Gemini API, and export failures into clean JSON {@link ApiErrorResponse} payloads.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidationError(MethodArgumentNotValidException ex) {
        List<String> details = ex.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .toList();

        log.warn("Request input validation failed: {}", details);
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "Input Validation Failed",
                "Please correct the highlighted input fields and try again.",
                details);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadablePayload(HttpMessageNotReadableException ex) {
        log.warn("Malformed JSON request body: {}", ex.getMostSpecificCause().getMessage());
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "Malformed Request Payload",
                "The JSON request body could not be parsed. Check field names and enum values.",
                List.of(ex.getMostSpecificCause().getMessage()));
    }

    @ExceptionHandler(GeminiConfigurationException.class)
    public ResponseEntity<ApiErrorResponse> handleConfigurationError(GeminiConfigurationException ex) {
        log.error("Gemini configuration error: {}", ex.getMessage());
        return buildResponse(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Gemini API Not Configured",
                ex.getMessage(),
                List.of("Set the GEMINI_API_KEY environment variable and restart the application."));
    }

    @ExceptionHandler(InvalidAgentOutputException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidAgentOutput(InvalidAgentOutputException ex) {
        log.error("AI output validation failed: {} -> {}", ex.getMessage(), ex.getValidationErrors());
        return buildResponse(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "AI Output Validation Failed",
                ex.getMessage(),
                ex.getValidationErrors());
    }

    @ExceptionHandler(GeminiApiException.class)
    public ResponseEntity<ApiErrorResponse> handleGeminiApiError(GeminiApiException ex) {
        log.error("Upstream Gemini API failure: {}", ex.getMessage());
        return buildResponse(
                HttpStatus.BAD_GATEWAY,
                "Gemini API Error",
                ex.getMessage(),
                List.of("Verify your GEMINI_API_KEY, model name, network connectivity, and API quota."));
    }

    @ExceptionHandler(ExcelExportException.class)
    public ResponseEntity<ApiErrorResponse> handleExcelExportError(ExcelExportException ex) {
        log.error("Excel export failure: {}", ex.getMessage());
        return buildResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Excel Export Error",
                ex.getMessage(),
                List.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpectedError(Exception ex) {
        log.error("Unhandled server exception: {}", ex.getMessage(), ex);
        return buildResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Internal Server Error",
                "An unexpected error occurred while processing your request.",
                List.of());
    }

    private ResponseEntity<ApiErrorResponse> buildResponse(
            HttpStatus status,
            String error,
            String message,
            List<String> details) {
        ApiErrorResponse payload = new ApiErrorResponse(status.value(), error, message, details);
        return ResponseEntity.status(status).body(payload);
    }
}
