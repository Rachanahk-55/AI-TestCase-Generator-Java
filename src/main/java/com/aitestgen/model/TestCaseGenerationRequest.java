package com.aitestgen.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;

/**
 * Validated request payload submitted from the web UI or REST API to generate test cases.
 */
public class TestCaseGenerationRequest {

    @NotBlank(message = "Feature or module name is required")
    @Size(min = 2, max = 120, message = "Feature name must be between 2 and 120 characters")
    private String featureName;

    @NotBlank(message = "Software requirements or user story must not be blank")
    @Size(min = 20, max = 10000, message = "Requirements must be between 20 and 10,000 characters")
    private String requirements;

    @Size(max = 2000, message = "Additional context must not exceed 2,000 characters")
    private String additionalContext;

    @NotEmpty(message = "Select at least one test type")
    private List<TestType> testTypes = new ArrayList<>(List.of(TestType.values()));

    public TestCaseGenerationRequest() {
    }

    public TestCaseGenerationRequest(
            String featureName,
            String requirements,
            String additionalContext,
            List<TestType> testTypes) {
        this.featureName = featureName;
        this.requirements = requirements;
        this.additionalContext = additionalContext;
        this.testTypes = (testTypes == null || testTypes.isEmpty())
                ? new ArrayList<>(List.of(TestType.values()))
                : new ArrayList<>(testTypes);
    }

    public String getFeatureName() {
        return featureName;
    }

    public void setFeatureName(String featureName) {
        this.featureName = featureName;
    }

    public String getRequirements() {
        return requirements;
    }

    public void setRequirements(String requirements) {
        this.requirements = requirements;
    }

    public String getAdditionalContext() {
        return additionalContext;
    }

    public void setAdditionalContext(String additionalContext) {
        this.additionalContext = additionalContext;
    }

    public List<TestType> getTestTypes() {
        return testTypes;
    }

    public void setTestTypes(List<TestType> testTypes) {
        this.testTypes = testTypes == null ? new ArrayList<>() : new ArrayList<>(testTypes);
    }
}
