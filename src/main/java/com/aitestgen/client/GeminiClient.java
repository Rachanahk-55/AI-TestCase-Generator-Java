package com.aitestgen.client;

/**
 * Abstraction over the Google Gemini API.
 *
 * <p>For Selenium/TestNG engineers: just like wrapping {@code WebDriver} behind an interface
 * makes tests easy to mock, keeping Gemini behind {@code GeminiClient} lets our TestNG tests
 * verify the AI agent workflow without making real network calls or spending API quota.
 */
public interface GeminiClient {

    /**
     * Sends a system instruction and user prompt to Gemini and requests a structured JSON response.
     *
     * @param systemInstruction role, rules, and QA methodology instructions for the AI agent
     * @param userPrompt        user story, requirements, and target test types
     * @return raw JSON string returned by Gemini
     */
    String generateStructuredJson(String systemInstruction, String userPrompt);

    /**
     * @return configured Gemini model identifier (e.g., {@code gemini-3.8-flash})
     */
    String getModelName();

    /**
     * @return {@code true} if a non-blank Gemini API key is configured in the environment
     */
    boolean isConfigured();
}
