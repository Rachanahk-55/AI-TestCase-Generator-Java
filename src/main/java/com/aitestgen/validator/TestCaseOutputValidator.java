package com.aitestgen.validator;

import com.aitestgen.exception.InvalidAgentOutputException;
import com.aitestgen.model.MissingAcceptanceCriterion;
import com.aitestgen.model.TestCase;
import com.aitestgen.model.TestCaseGenerationResponse;
import com.aitestgen.model.TestType;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Strictly parses and validates Gemini's structured JSON output before it can ever be
 * displayed in the UI or exported to Excel.
 */
@Component
public class TestCaseOutputValidator {

    private static final Logger log = LoggerFactory.getLogger(TestCaseOutputValidator.class);

    private final ObjectMapper objectMapper;
    private final Validator beanValidator;

    public TestCaseOutputValidator(ObjectMapper objectMapper, Validator beanValidator) {
        this.objectMapper = objectMapper;
        this.beanValidator = beanValidator;
    }

    /**
     * Parses raw JSON returned by Gemini and enforces schema + QA business rules.
     *
     * @param rawJson        raw string from Gemini
     * @param requestedTypes test types requested by the user (all must be covered)
     * @return validated {@link TestCaseGenerationResponse}
     * @throws InvalidAgentOutputException if JSON is malformed or violates any validation rule
     */
    public TestCaseGenerationResponse parseAndValidate(String rawJson, Collection<TestType> requestedTypes) {
        if (rawJson == null || rawJson.isBlank()) {
            throw new InvalidAgentOutputException(
                    "Gemini returned an empty response.",
                    List.of("Raw JSON response from Gemini is empty or null."));
        }

        String cleanedJson = stripMarkdownCodeFences(rawJson);
        TestCaseGenerationResponse response;
        try {
            response = objectMapper.readValue(cleanedJson, TestCaseGenerationResponse.class);
        } catch (JsonProcessingException ex) {
            log.warn("Failed to parse Gemini JSON output: {}", ex.getOriginalMessage());
            throw new InvalidAgentOutputException(
                    "Gemini output is not valid JSON matching the expected test case schema.",
                    List.of("JSON parsing failed: " + ex.getOriginalMessage()),
                    ex);
        }

        validateResponse(response, requestedTypes);
        return response;
    }

    /**
     * Validates an already-deserialized {@link TestCaseGenerationResponse} before display or Excel export.
     *
     * @param response       response payload to verify
     * @param requestedTypes optional required test types; pass {@code null} or empty when validating
     *                       for export of an already-generated response
     */
    public void validateResponse(TestCaseGenerationResponse response, Collection<TestType> requestedTypes) {
        if (response == null) {
            throw new InvalidAgentOutputException(
                    "Test case payload is null.",
                    List.of("Response object must not be null."));
        }

        normalizeWhitespace(response);

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        // 1. Jakarta Bean Validation constraints across response, testCases, and missingAcceptanceCriteria
        Set<ConstraintViolation<TestCaseGenerationResponse>> violations = beanValidator.validate(response);
        for (ConstraintViolation<TestCaseGenerationResponse> violation : violations) {
            errors.add(violation.getPropertyPath() + ": " + violation.getMessage());
        }

        // 2. Enforce clear separation between explicit requirements and assumptions
        Set<String> normalizedRequirements = response.getExplicitRequirements().stream()
                .filter(item -> item != null && !item.isBlank())
                .map(item -> item.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());

        for (String assumption : response.getAssumptions()) {
            if (assumption != null && normalizedRequirements.contains(assumption.trim().toLowerCase(Locale.ROOT))) {
                errors.add("Assumptions must be distinct from explicitRequirements (duplicate entry: '"
                        + assumption + "').");
            }
        }

        // 3. Validate unique Gap IDs in missingAcceptanceCriteria
        Set<String> seenGapIds = new HashSet<>();
        for (int i = 0; i < response.getMissingAcceptanceCriteria().size(); i++) {
            MissingAcceptanceCriterion gap = response.getMissingAcceptanceCriteria().get(i);
            if (gap == null) {
                errors.add("missingAcceptanceCriteria[" + i + "] must not be null.");
                continue;
            }
            if (gap.getGapId() != null && !gap.getGapId().isBlank()) {
                String key = gap.getGapId().toUpperCase(Locale.ROOT);
                if (!seenGapIds.add(key)) {
                    errors.add("Duplicate missing acceptance criterion gapId: '" + gap.getGapId() + "'.");
                }
            }
        }

        // 4. Validate unique Test Case IDs and step integrity
        Set<String> seenTestCaseIds = new HashSet<>();
        Set<TestType> coveredTypes = EnumSet.noneOf(TestType.class);

        for (int i = 0; i < response.getTestCases().size(); i++) {
            TestCase tc = response.getTestCases().get(i);
            if (tc == null) {
                errors.add("testCases[" + i + "] must not be null.");
                continue;
            }

            if (tc.getTestCaseId() != null && !tc.getTestCaseId().isBlank()) {
                String idKey = tc.getTestCaseId().toUpperCase(Locale.ROOT);
                if (!seenTestCaseIds.add(idKey)) {
                    errors.add("Duplicate testCaseId found: '" + tc.getTestCaseId() + "'.");
                }
            }

            if (tc.getTestSteps() == null || tc.getTestSteps().isEmpty()) {
                errors.add("Test case '" + tc.getTestCaseId() + "' must contain at least one test step.");
            } else {
                boolean hasBlankStep = tc.getTestSteps().stream().anyMatch(s -> s == null || s.isBlank());
                if (hasBlankStep) {
                    errors.add("Test case '" + tc.getTestCaseId() + "' contains a blank test step.");
                }
            }

            if (tc.getTestType() != null) {
                coveredTypes.add(tc.getTestType());
            }
        }

        // 5. Verify coverage of every requested test type
        if (requestedTypes != null && !requestedTypes.isEmpty()) {
            for (TestType requiredType : requestedTypes) {
                if (!coveredTypes.contains(requiredType)) {
                    errors.add("Missing test case coverage for requested testType: " + requiredType.name()
                            + " (" + requiredType.getDisplayName() + ").");
                }
            }
        }

        // 6. Non-blocking QA advisory warnings
        if (response.getMissingAcceptanceCriteria().isEmpty()) {
            warnings.add("No missing acceptance criteria were flagged; review requirements manually for hidden edge cases.");
        }
        if (response.getAssumptions().isEmpty()) {
            warnings.add("No assumptions were listed; verify whether any implicit defaults exist in the test cases.");
        }
        response.setValidationWarnings(warnings);

        if (!errors.isEmpty()) {
            log.warn("Structured output validation failed with {} error(s): {}", errors.size(), errors);
            throw new InvalidAgentOutputException(
                    "Gemini structured output failed validation (" + errors.size() + " issue(s)).",
                    errors);
        }

        log.info("Structured output validated successfully: {} test cases, {} explicit requirements, "
                        + "{} assumptions, {} missing acceptance criteria",
                response.getTestCases().size(),
                response.getExplicitRequirements().size(),
                response.getAssumptions().size(),
                response.getMissingAcceptanceCriteria().size());
    }

    private String stripMarkdownCodeFences(String raw) {
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
            trimmed = trimmed.trim();
        }
        return trimmed;
    }

    private void normalizeWhitespace(TestCaseGenerationResponse response) {
        if (response.getFeatureName() != null) {
            response.setFeatureName(response.getFeatureName().trim());
        }
        if (response.getRequirementSummary() != null) {
            response.setRequirementSummary(response.getRequirementSummary().trim());
        }
        response.setExplicitRequirements(trimList(response.getExplicitRequirements()));
        response.setAssumptions(trimList(response.getAssumptions()));

        for (MissingAcceptanceCriterion gap : response.getMissingAcceptanceCriteria()) {
            if (gap != null) {
                gap.setGapId(trimNullable(gap.getGapId()));
                gap.setMissingCriterion(trimNullable(gap.getMissingCriterion()));
                gap.setRiskImpact(trimNullable(gap.getRiskImpact()));
                gap.setClarifyingQuestion(trimNullable(gap.getClarifyingQuestion()));
            }
        }

        for (TestCase tc : response.getTestCases()) {
            if (tc != null) {
                tc.setTestCaseId(trimNullable(tc.getTestCaseId()));
                tc.setTestScenario(trimNullable(tc.getTestScenario()));
                tc.setPreconditions(trimNullable(tc.getPreconditions()));
                tc.setTestSteps(trimList(tc.getTestSteps()));
                tc.setTestData(trimNullable(tc.getTestData()));
                tc.setExpectedResult(trimNullable(tc.getExpectedResult()));
            }
        }
    }

    private List<String> trimList(List<String> items) {
        if (items == null) {
            return new ArrayList<>();
        }
        return items.stream()
                .map(this::trimNullable)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private String trimNullable(String value) {
        return value == null ? null : value.trim();
    }
}
