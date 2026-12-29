package com.aitestgen.agent;

import com.aitestgen.model.TestCaseGenerationRequest;
import com.aitestgen.model.TestType;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Constructs deterministic, QA-grounded prompts for the Test Case Generator AI Agent.
 */
@Component
public class TestCasePromptBuilder {

    public String buildSystemInstruction() {
        return """
                You are a Senior QA Automation Architect and Principal Test Engineer.
                Your task is to analyze software requirements or user stories and produce a structured,
                audit-ready QA analysis and test case suite in strict JSON format.

                MANDATORY ANALYSIS RULES:
                1. Distinguish Explicit Requirements from Assumptions:
                   - Put ONLY behaviors, rules, and constraints explicitly stated in the user's input
                     into "explicitRequirements".
                   - Put ANY inferred defaults, implied limits, or unstated behaviors you had to assume
                     into "assumptions". Never copy an explicit requirement into "assumptions" or vice versa.
                2. Identify Missing Acceptance Criteria:
                   - Proactively spot ambiguities, unstated error handling, missing boundary limits,
                     missing non-functional/security rules, or unclear role permissions.
                   - Record each gap in "missingAcceptanceCriteria" with a unique gapId (e.g., AC-GAP-001),
                     a clear missingCriterion, its riskImpact, and an actionable clarifyingQuestion for the PO/BA.
                3. Comprehensive Test Design:
                   - Apply ISTQB test design techniques: Equivalence Partitioning, Boundary Value Analysis,
                     Negative Testing, Functional Flow Verification, and OWASP-aligned Security Testing.
                   - Cover EVERY requested test type with at least one thorough, concrete test case.
                   - Use unique sequential Test Case IDs: TC-001, TC-002, TC-003, etc.
                   - Populate ALL 8 mandatory fields for every test case:
                     testCaseId, testScenario, preconditions, testSteps (ordered non-empty list),
                     testData (concrete values), expectedResult (observable & verifiable),
                     priority (HIGH, MEDIUM, or LOW), and testType (POSITIVE, NEGATIVE,
                     BOUNDARY_VALUE, FUNCTIONAL, or SECURITY).
                   - If a test case relies on an assumption, explicitly mention "[Based on Assumption]" in
                     its preconditions or expectedResult so reviewers can trace it.
                4. Output Format:
                   - Respond ONLY with valid JSON matching the required schema.
                   - Do not include markdown code fences, prose explanations, or extra wrapper text.
                """;
    }

    public String buildUserPrompt(TestCaseGenerationRequest request) {
        String requestedTypes = request.getTestTypes().stream()
                .map(type -> type.name() + " (" + type.getDisplayName() + ")")
                .collect(Collectors.joining(", "));

        StringBuilder sb = new StringBuilder();
        sb.append("Analyze the following software requirement and generate structured QA artifacts.\n\n");
        sb.append("Feature / Module Name:\n")
                .append(request.getFeatureName().trim())
                .append("\n\n");
        sb.append("Software Requirements / User Story:\n")
                .append(request.getRequirements().trim())
                .append("\n\n");

        if (request.getAdditionalContext() != null && !request.getAdditionalContext().isBlank()) {
            sb.append("Additional Context / Constraints:\n")
                    .append(request.getAdditionalContext().trim())
                    .append("\n\n");
        }

        sb.append("Required Test Types (include at least 2 test cases per selected type where meaningful, ")
                .append("and minimum 1 per selected type):\n")
                .append(requestedTypes)
                .append("\n\n");
        sb.append("Remember: clearly separate explicitRequirements from assumptions, identify ")
                .append("missingAcceptanceCriteria, and return strictly valid JSON.");
        return sb.toString();
    }

    /**
     * Builds a corrective follow-up prompt when Gemini's first output fails schema or
     * business-rule validation, enabling agentic self-repair.
     */
    public String buildRepairPrompt(
            TestCaseGenerationRequest request,
            String previousRawOutput,
            List<String> validationErrors) {

        String errorList = validationErrors.stream()
                .map(err -> "- " + err)
                .collect(Collectors.joining("\n"));

        String requestedTypes = request.getTestTypes().stream()
                .map(TestType::name)
                .collect(Collectors.joining(", "));

        return """
                Your previous JSON output failed automated QA validation. Fix ALL errors listed below
                and return a complete, corrected JSON object matching the schema.

                Validation Errors to Fix:
                %s

                Required Test Types: %s
                Feature Name: %s
                Original Requirements:
                %s

                Previous Invalid Output (for reference):
                %s

                Return ONLY the corrected valid JSON object.
                """.formatted(
                errorList,
                requestedTypes,
                request.getFeatureName().trim(),
                request.getRequirements().trim(),
                previousRawOutput == null ? "<empty>" : previousRawOutput);
    }
}
