package com.aitestgen.exception;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Thrown when Gemini's structured JSON output fails schema or QA business-rule validation.
 */
public class InvalidAgentOutputException extends RuntimeException {

    private final List<String> validationErrors;

    public InvalidAgentOutputException(String message, List<String> validationErrors) {
        super(message);
        this.validationErrors = validationErrors == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(validationErrors));
    }

    public InvalidAgentOutputException(String message, List<String> validationErrors, Throwable cause) {
        super(message, cause);
        this.validationErrors = validationErrors == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(validationErrors));
    }

    public List<String> getValidationErrors() {
        return validationErrors;
    }
}
