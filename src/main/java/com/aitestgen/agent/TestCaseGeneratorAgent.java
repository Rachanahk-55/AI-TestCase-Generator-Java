package com.aitestgen.agent;

import com.aitestgen.client.GeminiClient;
import com.aitestgen.config.GeminiProperties;
import com.aitestgen.exception.InvalidAgentOutputException;
import com.aitestgen.model.TestCaseGenerationRequest;
import com.aitestgen.model.TestCaseGenerationResponse;
import com.aitestgen.validator.TestCaseOutputValidator;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Core AI Agent that orchestrates the end-to-end requirement analysis and test case design workflow:
 *
 * <ol>
 *   <li><strong>Plan &amp; Prompt</strong>: Builds QA architect instructions emphasizing explicit
 *       requirements vs. assumptions and missing acceptance criteria discovery.</li>
 *   <li><strong>Generate</strong>: Invokes Google Gemini with a strict JSON response schema.</li>
 *   <li><strong>Validate</strong>: Runs {@link TestCaseOutputValidator} to verify all 8 fields,
 *       unique IDs, coverage of every requested test type, and assumption separation.</li>
 *   <li><strong>Self-Repair</strong>: If validation fails, feeds the exact validation errors back
 *       to Gemini up to {@code maxRepairAttempts} times before failing fast.</li>
 * </ol>
 */
@Service
public class TestCaseGeneratorAgent {

    private static final Logger log = LoggerFactory.getLogger(TestCaseGeneratorAgent.class);

    private final GeminiClient geminiClient;
    private final TestCasePromptBuilder promptBuilder;
    private final TestCaseOutputValidator outputValidator;
    private final GeminiProperties geminiProperties;

    public TestCaseGeneratorAgent(
            GeminiClient geminiClient,
            TestCasePromptBuilder promptBuilder,
            TestCaseOutputValidator outputValidator,
            GeminiProperties geminiProperties) {
        this.geminiClient = geminiClient;
        this.promptBuilder = promptBuilder;
        this.outputValidator = outputValidator;
        this.geminiProperties = geminiProperties;
    }

    public TestCaseGenerationResponse analyzeAndGenerate(TestCaseGenerationRequest request) {
        log.info("Starting AI Test Case Generator Agent for feature='{}' with testTypes={}",
                request.getFeatureName(), request.getTestTypes());

        String systemInstruction = promptBuilder.buildSystemInstruction();
        String currentPrompt = promptBuilder.buildUserPrompt(request);
        int maxAttempts = 1 + geminiProperties.getMaxRepairAttempts();

        InvalidAgentOutputException lastValidationException = null;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            log.info("Agent generation attempt {}/{} for feature='{}'",
                    attempt, maxAttempts, request.getFeatureName());

            String rawJson = geminiClient.generateStructuredJson(systemInstruction, currentPrompt);

            try {
                TestCaseGenerationResponse validated = outputValidator.parseAndValidate(
                        rawJson, request.getTestTypes());

                if (validated.getFeatureName() == null || validated.getFeatureName().isBlank()) {
                    validated.setFeatureName(request.getFeatureName().trim());
                }
                validated.setModelUsed(geminiClient.getModelName());
                validated.setGeneratedAt(Instant.now());

                log.info("Agent completed successfully on attempt {}/{} with {} test cases",
                        attempt, maxAttempts, validated.getTestCases().size());
                return validated;

            } catch (InvalidAgentOutputException ex) {
                lastValidationException = ex;
                log.warn("Attempt {}/{} failed structured validation: {}",
                        attempt, maxAttempts, ex.getValidationErrors());

                if (attempt < maxAttempts) {
                    log.info("Triggering agent self-repair pass with {} validation error(s)",
                            ex.getValidationErrors().size());
                    currentPrompt = promptBuilder.buildRepairPrompt(
                            request, rawJson, ex.getValidationErrors());
                }
            }
        }

        throw lastValidationException != null
                ? lastValidationException
                : new InvalidAgentOutputException("Agent failed to produce valid test cases.", java.util.List.of());
    }
}
