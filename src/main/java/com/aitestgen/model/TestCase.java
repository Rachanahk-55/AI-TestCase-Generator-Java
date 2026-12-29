package com.aitestgen.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.List;

/**
 * Represents a single structured QA test case with all eight mandatory fields.
 */
public class TestCase {

    @NotBlank(message = "Test Case ID is required")
    private String testCaseId;

    @NotBlank(message = "Test Scenario is required")
    private String testScenario;

    @NotBlank(message = "Preconditions are required")
    private String preconditions;

    @NotEmpty(message = "At least one test step is required")
    private List<@NotBlank(message = "Test step must not be blank") String> testSteps = new ArrayList<>();

    @NotBlank(message = "Test Data is required")
    private String testData;

    @NotBlank(message = "Expected Result is required")
    private String expectedResult;

    @NotNull(message = "Priority is required")
    private Priority priority;

    @NotNull(message = "Test Type is required")
    private TestType testType;

    public TestCase() {
    }

    public TestCase(
            String testCaseId,
            String testScenario,
            String preconditions,
            List<String> testSteps,
            String testData,
            String expectedResult,
            Priority priority,
            TestType testType) {
        this.testCaseId = testCaseId;
        this.testScenario = testScenario;
        this.preconditions = preconditions;
        this.testSteps = testSteps == null ? new ArrayList<>() : new ArrayList<>(testSteps);
        this.testData = testData;
        this.expectedResult = expectedResult;
        this.priority = priority;
        this.testType = testType;
    }

    public String getTestCaseId() {
        return testCaseId;
    }

    public void setTestCaseId(String testCaseId) {
        this.testCaseId = testCaseId;
    }

    public String getTestScenario() {
        return testScenario;
    }

    public void setTestScenario(String testScenario) {
        this.testScenario = testScenario;
    }

    public String getPreconditions() {
        return preconditions;
    }

    public void setPreconditions(String preconditions) {
        this.preconditions = preconditions;
    }

    public List<String> getTestSteps() {
        return testSteps;
    }

    public void setTestSteps(List<String> testSteps) {
        this.testSteps = testSteps == null ? new ArrayList<>() : new ArrayList<>(testSteps);
    }

    public String getTestData() {
        return testData;
    }

    public void setTestData(String testData) {
        this.testData = testData;
    }

    public String getExpectedResult() {
        return expectedResult;
    }

    public void setExpectedResult(String expectedResult) {
        this.expectedResult = expectedResult;
    }

    public Priority getPriority() {
        return priority;
    }

    public void setPriority(Priority priority) {
        this.priority = priority;
    }

    public TestType getTestType() {
        return testType;
    }

    public void setTestType(TestType testType) {
        this.testType = testType;
    }
}
