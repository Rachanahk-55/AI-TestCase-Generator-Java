package com.aitestgen.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Type-safe binding for {@code gemini.api.*} properties from {@code application.yml}
 * and OS environment variables ({@code GEMINI_API_KEY}, {@code GEMINI_MODEL}, etc.).
 *
 * <p>Note: {@link #toString()} intentionally masks the API key so credentials can never
 * leak into application logs.
 */
@ConfigurationProperties(prefix = "gemini.api")
public class GeminiProperties {

    private String key = "";
    private String model = "gemini-3.8-flash";
    private float temperature = 0.2f;
    private int maxOutputTokens = 8192;
    private int maxRepairAttempts = 1;

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key == null ? "" : key.trim();
    }

    public boolean hasApiKey() {
        return key != null && !key.isBlank();
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = (model == null || model.isBlank()) ? "gemini-3.8-flash" : model.trim();
    }

    public float getTemperature() {
        return temperature;
    }

    public void setTemperature(float temperature) {
        this.temperature = temperature;
    }

    public int getMaxOutputTokens() {
        return maxOutputTokens;
    }

    public void setMaxOutputTokens(int maxOutputTokens) {
        this.maxOutputTokens = maxOutputTokens;
    }

    public int getMaxRepairAttempts() {
        return maxRepairAttempts;
    }

    public void setMaxRepairAttempts(int maxRepairAttempts) {
        this.maxRepairAttempts = Math.max(0, maxRepairAttempts);
    }

    @Override
    public String toString() {
        return "GeminiProperties{"
                + "key='" + (hasApiKey() ? "***CONFIGURED***" : "NOT_SET") + '\''
                + ", model='" + model + '\''
                + ", temperature=" + temperature
                + ", maxOutputTokens=" + maxOutputTokens
                + ", maxRepairAttempts=" + maxRepairAttempts
                + '}';
    }
}
