package com.aitestgen.client;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds the JSON Schema passed to Gemini's structured output configuration so that
 * Gemini returns predictable, machine-readable JSON matching our Java DTOs.
 */
public final class GeminiResponseSchema {

    private GeminiResponseSchema() {
    }

    public static Map<String, Object> testCaseGenerationSchema() {
        Map<String, Object> testCaseProperties = new LinkedHashMap<>();
        testCaseProperties.put("testCaseId", stringSchema("Unique test case ID such as TC-001"));
        testCaseProperties.put("testScenario", stringSchema("Concise description of what is being tested"));
        testCaseProperties.put("preconditions", stringSchema("System state or prerequisites before execution"));
        testCaseProperties.put("testSteps", arrayOfStringsSchema("Ordered list of actionable execution steps"));
        testCaseProperties.put("testData", stringSchema("Concrete input values, payloads, or test data"));
        testCaseProperties.put("expectedResult", stringSchema("Observable, verifiable expected outcome"));
        testCaseProperties.put("priority", enumSchema(
                "Business and risk priority",
                List.of("HIGH", "MEDIUM", "LOW")));
        testCaseProperties.put("testType", enumSchema(
                "Category of test case",
                List.of("POSITIVE", "NEGATIVE", "BOUNDARY_VALUE", "FUNCTIONAL", "SECURITY")));

        Map<String, Object> testCaseItem = new LinkedHashMap<>();
        testCaseItem.put("type", "object");
        testCaseItem.put("properties", testCaseProperties);
        testCaseItem.put("required", List.of(
                "testCaseId",
                "testScenario",
                "preconditions",
                "testSteps",
                "testData",
                "expectedResult",
                "priority",
                "testType"));

        Map<String, Object> gapProperties = new LinkedHashMap<>();
        gapProperties.put("gapId", stringSchema("Unique gap ID such as AC-GAP-001"));
        gapProperties.put("missingCriterion", stringSchema("Missing or ambiguous acceptance criterion"));
        gapProperties.put("riskImpact", stringSchema("Quality, business, or security risk if left undefined"));
        gapProperties.put("clarifyingQuestion", stringSchema("Specific question for Product Owner or BA"));

        Map<String, Object> gapItem = new LinkedHashMap<>();
        gapItem.put("type", "object");
        gapItem.put("properties", gapProperties);
        gapItem.put("required", List.of(
                "gapId",
                "missingCriterion",
                "riskImpact",
                "clarifyingQuestion"));

        Map<String, Object> rootProperties = new LinkedHashMap<>();
        rootProperties.put("featureName", stringSchema("Name of the feature or module under test"));
        rootProperties.put("requirementSummary", stringSchema("Concise QA summary of the provided requirements"));
        rootProperties.put("explicitRequirements", arrayOfStringsSchema(
                "Requirements explicitly stated in the user input (never include assumptions here)"));
        rootProperties.put("assumptions", arrayOfStringsSchema(
                "Assumptions inferred by the agent where requirements were unspecified (clearly separated from explicit requirements)"));
        rootProperties.put("missingAcceptanceCriteria", arrayOfObjectsSchema(
                "Missing or ambiguous acceptance criteria identified in the input",
                gapItem));
        rootProperties.put("testCases", arrayOfObjectsSchema(
                "Comprehensive list of generated QA test cases",
                testCaseItem));

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("type", "object");
        root.put("properties", rootProperties);
        root.put("required", List.of(
                "featureName",
                "requirementSummary",
                "explicitRequirements",
                "assumptions",
                "missingAcceptanceCriteria",
                "testCases"));
        return root;
    }

    private static Map<String, Object> stringSchema(String description) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("type", "string");
        map.put("description", description);
        return map;
    }

    private static Map<String, Object> enumSchema(String description, List<String> allowedValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("type", "string");
        map.put("description", description);
        map.put("enum", allowedValues);
        return map;
    }

    private static Map<String, Object> arrayOfStringsSchema(String description) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("type", "string");
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("type", "array");
        map.put("description", description);
        map.put("items", item);
        return map;
    }

    private static Map<String, Object> arrayOfObjectsSchema(String description, Map<String, Object> itemSchema) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("type", "array");
        map.put("description", description);
        map.put("items", itemSchema);
        return map;
    }
}
