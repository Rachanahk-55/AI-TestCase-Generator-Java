package com.aitestgen.exception;

/**
 * Thrown when required Gemini API configuration (such as GEMINI_API_KEY) is missing.
 */
public class GeminiConfigurationException extends RuntimeException {

    public GeminiConfigurationException(String message) {
        super(message);
    }
}
