package com.aitestgen.validator;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.expectThrows;

import com.aitestgen.exception.InvalidAgentOutputException;
import com.aitestgen.model.TestCaseGenerationResponse;
import com.aitestgen.model.TestType;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.List;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

public class TestCaseOutputValidatorTest {

    private TestCaseOutputValidator outputValidator;

    @BeforeMethod
    public void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        Validator beanValidator = Validation.buildDefaultValidatorFactory().getValidator();
        outputValidator = new TestCaseOutputValidator(objectMapper, beanValidator);
    }

    @Test(description = "Should parse and validate complete structured JSON covering all 5 test types")
    public void shouldAcceptValidStructuredJson() {
        String validJson = buildValidJsonPayload();

        TestCaseGenerationResponse response = outputValidator.parseAndValidate(
                validJson, List.of(TestType.values()));

        assertEquals(response.getFeatureName(), "User Login");
        assertEquals(response.getExplicitRequirements().size(), 2);
        assertEquals(response.getAssumptions().size(), 1);
        assertEquals(response.getMissingAcceptanceCriteria().size(), 1);
        assertEquals(response.getTestCases().size(), 5);
    }

    @Test(description = "Should strip accidental markdown JSON code fences and validate cleanly")
    public void shouldStripMarkdownCodeFences() {
        String fencedJson = "```json\n" + buildValidJsonPayload() + "\n```";

        TestCaseGenerationResponse response = outputValidator.parseAndValidate(
                fencedJson, List.of(TestType.values()));

        assertEquals(response.getTestCases().size(), 5);
    }

    @Test(description = "Should reject malformed JSON returned by Gemini")
    public void shouldRejectMalformedJson() {
        InvalidAgentOutputException ex = expectThrows(
                InvalidAgentOutputException.class,
                () -> outputValidator.parseAndValidate("{not valid json", List.of(TestType.POSITIVE)));

        assertTrue(ex.getMessage().contains("not valid JSON"));
    }

    @Test(description = "Should reject duplicate Test Case IDs")
    public void shouldRejectDuplicateTestCaseIds() {
        String jsonWithDuplicateIds = buildValidJsonPayload().replace("\"TC-002\"", "\"TC-001\"");

        InvalidAgentOutputException ex = expectThrows(
                InvalidAgentOutputException.class,
                () -> outputValidator.parseAndValidate(jsonWithDuplicateIds, List.of(TestType.values())));

        assertTrue(ex.getValidationErrors().stream()
                .anyMatch(msg -> msg.contains("Duplicate testCaseId")));
    }

    @Test(description = "Should reject output missing a requested test type (e.g., SECURITY)")
    public void shouldRejectMissingRequestedTestType() {
        String jsonWithoutSecurity = buildValidJsonPayload().replace("\"SECURITY\"", "\"POSITIVE\"");

        InvalidAgentOutputException ex = expectThrows(
                InvalidAgentOutputException.class,
                () -> outputValidator.parseAndValidate(jsonWithoutSecurity, List.of(TestType.values())));

        assertTrue(ex.getValidationErrors().stream()
                .anyMatch(msg -> msg.contains("Missing test case coverage for requested testType: SECURITY")));
    }

    @Test(description = "Should reject when an assumption duplicates an explicit requirement verbatim")
    public void shouldRejectOverlappingRequirementAndAssumption() {
        String jsonWithOverlap = buildValidJsonPayload().replace(
                "\"Session expires after 30 minutes of inactivity\"",
                "\"Account locks for 15 minutes after 5 failed login attempts\"");

        InvalidAgentOutputException ex = expectThrows(
                InvalidAgentOutputException.class,
                () -> outputValidator.parseAndValidate(jsonWithOverlap, List.of(TestType.values())));

        assertTrue(ex.getValidationErrors().stream()
                .anyMatch(msg -> msg.contains("Assumptions must be distinct from explicitRequirements")));
    }

    @Test(description = "Should reject test cases with missing mandatory fields")
    public void shouldRejectMissingMandatoryTestCaseFields() {
        String jsonWithBlankExpected = buildValidJsonPayload().replace(
                "\"User is redirected to /dashboard with an active session\"",
                "\"\"");

        InvalidAgentOutputException ex = expectThrows(
                InvalidAgentOutputException.class,
                () -> outputValidator.parseAndValidate(jsonWithBlankExpected, List.of(TestType.values())));

        assertTrue(ex.getValidationErrors().stream()
                .anyMatch(msg -> msg.contains("expectedResult")));
    }

    static String buildValidJsonPayload() {
        return """
                {
                  "featureName": "User Login",
                  "requirementSummary": "Registered users authenticate using email and password with lockout protection.",
                  "explicitRequirements": [
                    "Registered users log in with email and password",
                    "Account locks for 15 minutes after 5 failed login attempts"
                  ],
                  "assumptions": [
                    "Session expires after 30 minutes of inactivity"
                  ],
                  "missingAcceptanceCriteria": [
                    {
                      "gapId": "AC-GAP-001",
                      "missingCriterion": "Exact error message format on locked accounts is unspecified",
                      "riskImpact": "Inconsistent UX or user enumeration risk",
                      "clarifyingQuestion": "Should locked accounts show remaining lockout time or a generic error?"
                    }
                  ],
                  "testCases": [
                    {
                      "testCaseId": "TC-001",
                      "testScenario": "Successful login with valid email and password",
                      "preconditions": "User account exists and is active",
                      "testSteps": ["Open login page", "Enter valid email and password", "Click Sign In"],
                      "testData": "email=alice@example.com, password=ValidPass!1",
                      "expectedResult": "User is redirected to /dashboard with an active session",
                      "priority": "HIGH",
                      "testType": "POSITIVE"
                    },
                    {
                      "testCaseId": "TC-002",
                      "testScenario": "Reject login with invalid password",
                      "preconditions": "User account exists and is active",
                      "testSteps": ["Open login page", "Enter valid email and wrong password", "Click Sign In"],
                      "testData": "email=alice@example.com, password=WrongPassword!",
                      "expectedResult": "Login fails with HTTP 401 and generic authentication error",
                      "priority": "HIGH",
                      "testType": "NEGATIVE"
                    },
                    {
                      "testCaseId": "TC-003",
                      "testScenario": "Verify account locks exactly on the 5th consecutive failed attempt",
                      "preconditions": "User has 4 consecutive failed login attempts",
                      "testSteps": ["Submit a 5th invalid password", "Attempt login with valid password immediately"],
                      "testData": "email=alice@example.com, attempt=5",
                      "expectedResult": "Account is locked for 15 minutes and valid password is rejected during lockout",
                      "priority": "HIGH",
                      "testType": "BOUNDARY_VALUE"
                    },
                    {
                      "testCaseId": "TC-004",
                      "testScenario": "Failed login counter resets after successful authentication",
                      "preconditions": "User has 3 consecutive failed attempts",
                      "testSteps": ["Log in with valid credentials", "Log out", "Enter wrong password twice"],
                      "testData": "email=alice@example.com",
                      "expectedResult": "Account remains unlocked because counter reset to 0 after success",
                      "priority": "MEDIUM",
                      "testType": "FUNCTIONAL"
                    },
                    {
                      "testCaseId": "TC-005",
                      "testScenario": "Prevent SQL injection via email field",
                      "preconditions": "Login page is accessible",
                      "testSteps": ["Enter SQL injection string in email field", "Submit login form"],
                      "testData": "email=' OR '1'='1' --, password=anything",
                      "expectedResult": "Input is parameterized/rejected and authentication fails safely without DB error",
                      "priority": "HIGH",
                      "testType": "SECURITY"
                    }
                  ]
                }
                """;
    }
}
