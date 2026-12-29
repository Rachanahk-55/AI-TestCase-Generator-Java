package com.aitestgen.exception;

/**
 * Thrown when communication with the Google Gemini API fails.
 */
public class GeminiApiException extends RuntimeException {

    public GeminiApiException(String message) {
        super(message);
    }

    public GeminiApiException(String message, Throwable cause) {
        super(message, cause);
    }
}
