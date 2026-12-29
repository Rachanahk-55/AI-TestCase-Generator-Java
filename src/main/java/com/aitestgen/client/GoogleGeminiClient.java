package com.aitestgen.client;

import com.aitestgen.config.GeminiProperties;
import com.aitestgen.exception.GeminiApiException;
import com.aitestgen.exception.GeminiConfigurationException;
import com.google.genai.Client;
import com.google.genai.types.Content;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.Part;
import jakarta.annotation.PreDestroy;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Production {@link GeminiClient} backed by the official Google Gen AI Java SDK.
 *
 * <p>Reads credentials solely from {@link GeminiProperties} (populated via {@code GEMINI_API_KEY}
 * environment variable) and lazily initializes the SDK client so the application can still boot
 * and run offline tests when no API key is configured.
 */
@Component
public class GoogleGeminiClient implements GeminiClient {

    private static final Logger log = LoggerFactory.getLogger(GoogleGeminiClient.class);

    private final GeminiProperties properties;
    private final Map<String, Object> responseJsonSchema;
    private volatile Client sdkClient;

    public GoogleGeminiClient(GeminiProperties properties) {
        this.properties = properties;
        this.responseJsonSchema = GeminiResponseSchema.testCaseGenerationSchema();
        log.info("Initialized GoogleGeminiClient with config: {}", properties);
    }

    @Override
    public String generateStructuredJson(String systemInstruction, String userPrompt) {
        Client client = getOrCreateClient();

        GenerateContentConfig config = GenerateContentConfig.builder()
                .systemInstruction(Content.fromParts(Part.fromText(systemInstruction)))
                .responseMimeType("application/json")
                .responseJsonSchema(responseJsonSchema)
                .temperature(properties.getTemperature())
                .maxOutputTokens(properties.getMaxOutputTokens())
                .candidateCount(1)
                .build();

        try {
            log.info("Calling Gemini API model='{}' for structured test case generation", properties.getModel());
            GenerateContentResponse response = client.models.generateContent(
                    properties.getModel(),
                    userPrompt,
                    config);

            String text = response == null ? null : response.text();
            if (text == null || text.isBlank()) {
                throw new GeminiApiException("Gemini API returned an empty response body.");
            }
            log.debug("Received structured JSON payload from Gemini ({} chars)", text.length());
            return text;
        } catch (GeminiApiException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Gemini API invocation failed for model='{}': {}", properties.getModel(), ex.getMessage(), ex);
            throw new GeminiApiException(
                    "Failed to generate test cases from Google Gemini API: " + ex.getMessage(), ex);
        }
    }

    @Override
    public String getModelName() {
        return properties.getModel();
    }

    @Override
    public boolean isConfigured() {
        return properties.hasApiKey();
    }

    private Client getOrCreateClient() {
        if (!properties.hasApiKey()) {
            throw new GeminiConfigurationException(
                    "GEMINI_API_KEY environment variable is not set. "
                            + "Set GEMINI_API_KEY before generating test cases (see README.md for setup instructions).");
        }
        if (sdkClient == null) {
            synchronized (this) {
                if (sdkClient == null) {
                    sdkClient = Client.builder()
                            .apiKey(properties.getKey())
                            .build();
                }
            }
        }
        return sdkClient;
    }

    @PreDestroy
    public void close() {
        if (sdkClient != null) {
            try {
                sdkClient.close();
            } catch (Exception ex) {
                log.warn("Error closing Gemini SDK client cleanly: {}", ex.getMessage());
            }
        }
    }
}
