package com.aitestgen.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Validated structured output returned by the AI Test Case Generator Agent.
 *
 * <p>Explicitly separates stated {@code explicitRequirements} from inferred {@code assumptions}
 * and records {@code missingAcceptanceCriteria} alongside the generated {@code testCases}.
 */
public class TestCaseGenerationResponse {

    @NotBlank(message = "Feature name is required")
    private String featureName;

    @NotBlank(message = "Requirement summary is required")
    private String requirementSummary;

    @NotEmpty(message = "At least one explicit requirement must be extracted")
    private List<@NotBlank(message = "Explicit requirement must not be blank") String> explicitRequirements = new ArrayList<>();

    private List<@NotBlank(message = "Assumption entry must not be blank") String> assumptions = new ArrayList<>();

    @Valid
    private List<MissingAcceptanceCriterion> missingAcceptanceCriteria = new ArrayList<>();

    @Valid
    @NotEmpty(message = "At least one test case must be generated")
    private List<TestCase> testCases = new ArrayList<>();

    private List<String> validationWarnings = new ArrayList<>();

    private String modelUsed;

    private Instant generatedAt;

    public TestCaseGenerationResponse() {
    }

    public String getFeatureName() {
        return featureName;
    }

    public void setFeatureName(String featureName) {
        this.featureName = featureName;
    }

    public String getRequirementSummary() {
        return requirementSummary;
    }

    public void setRequirementSummary(String requirementSummary) {
        this.requirementSummary = requirementSummary;
    }

    public List<String> getExplicitRequirements() {
        return explicitRequirements;
    }

    public void setExplicitRequirements(List<String> explicitRequirements) {
        this.explicitRequirements = explicitRequirements == null
                ? new ArrayList<>()
                : new ArrayList<>(explicitRequirements);
    }

    public List<String> getAssumptions() {
        return assumptions;
    }

    public void setAssumptions(List<String> assumptions) {
        this.assumptions = assumptions == null
                ? new ArrayList<>()
                : new ArrayList<>(assumptions);
    }

    public List<MissingAcceptanceCriterion> getMissingAcceptanceCriteria() {
        return missingAcceptanceCriteria;
    }

    public void setMissingAcceptanceCriteria(List<MissingAcceptanceCriterion> missingAcceptanceCriteria) {
        this.missingAcceptanceCriteria = missingAcceptanceCriteria == null
                ? new ArrayList<>()
                : new ArrayList<>(missingAcceptanceCriteria);
    }

    public List<TestCase> getTestCases() {
        return testCases;
    }

    public void setTestCases(List<TestCase> testCases) {
        this.testCases = testCases == null
                ? new ArrayList<>()
                : new ArrayList<>(testCases);
    }

    public List<String> getValidationWarnings() {
        return validationWarnings;
    }

    public void setValidationWarnings(List<String> validationWarnings) {
        this.validationWarnings = validationWarnings == null
                ? new ArrayList<>()
                : new ArrayList<>(validationWarnings);
    }

    public String getModelUsed() {
        return modelUsed;
    }

    public void setModelUsed(String modelUsed) {
        this.modelUsed = modelUsed;
    }

    public Instant getGeneratedAt() {
        return generatedAt;
    }

    public void setGeneratedAt(Instant generatedAt) {
        this.generatedAt = generatedAt;
    }
}
