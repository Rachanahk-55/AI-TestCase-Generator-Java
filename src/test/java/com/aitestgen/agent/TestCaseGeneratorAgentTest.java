package com.aitestgen.agent;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.expectThrows;

import com.aitestgen.client.GeminiClient;
import com.aitestgen.config.GeminiProperties;
import com.aitestgen.exception.InvalidAgentOutputException;
import com.aitestgen.model.TestCaseGenerationRequest;
import com.aitestgen.model.TestCaseGenerationResponse;
import com.aitestgen.model.TestType;
import com.aitestgen.validator.TestCaseOutputValidator;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import java.util.List;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

public class TestCaseGeneratorAgentTest {

    @Mock
    private GeminiClient geminiClient;

    private AutoCloseable mocks;
    private TestCaseGeneratorAgent agent;

    @BeforeMethod
    public void setUp() {
        mocks = MockitoAnnotations.openMocks(this);

        GeminiProperties properties = new GeminiProperties();
        properties.setModel("gemini-3.8-flash");
        properties.setMaxRepairAttempts(1);

        TestCasePromptBuilder promptBuilder = new TestCasePromptBuilder();
        TestCaseOutputValidator validator = new TestCaseOutputValidator(
                new ObjectMapper(),
                Validation.buildDefaultValidatorFactory().getValidator());

        agent = new TestCaseGeneratorAgent(geminiClient, promptBuilder, validator, properties);
    }

    @AfterMethod
    public void tearDown() throws Exception {
        if (mocks != null) {
            mocks.close();
        }
    }

    @Test(description = "Should return validated test cases on first attempt and stamp model metadata")
    public void shouldGenerateAndValidateOnFirstAttempt() {
        TestCaseGenerationRequest request = sampleRequest();
        when(geminiClient.getModelName()).thenReturn("gemini-3.8-flash");
        when(geminiClient.generateStructuredJson(anyString(), anyString()))
                .thenReturn(validPayload());

        TestCaseGenerationResponse response = agent.analyzeAndGenerate(request);

        assertEquals(response.getFeatureName(), "User Login");
        assertEquals(response.getModelUsed(), "gemini-3.8-flash");
        assertNotNull(response.getGeneratedAt());
        assertEquals(response.getTestCases().size(), 5);
        verify(geminiClient, times(1)).generateStructuredJson(anyString(), anyString());
    }

    @Test(description = "Should self-repair when Gemini first returns invalid output missing SECURITY coverage")
    public void shouldTriggerSelfRepairWhenFirstAttemptFailsValidation() {
        TestCaseGenerationRequest request = sampleRequest();
        String invalidFirstResponse = validPayload().replace("\"SECURITY\"", "\"POSITIVE\"");

        when(geminiClient.getModelName()).thenReturn("gemini-3.8-flash");
        when(geminiClient.generateStructuredJson(anyString(), anyString()))
                .thenReturn(invalidFirstResponse)
                .thenReturn(validPayload());

        TestCaseGenerationResponse response = agent.analyzeAndGenerate(request);

        assertEquals(response.getTestCases().size(), 5);

        ArgumentCaptor<String> userPromptCaptor = ArgumentCaptor.forClass(String.class);
        verify(geminiClient, times(2)).generateStructuredJson(anyString(), userPromptCaptor.capture());

        String repairPrompt = userPromptCaptor.getAllValues().get(1);
        assertTrue(repairPrompt.contains("Validation Errors to Fix"));
        assertTrue(repairPrompt.contains("SECURITY"));
    }

    @Test(description = "Should throw InvalidAgentOutputException after exhausting repair attempts")
    public void shouldFailWhenRepairAttemptsExhausted() {
        TestCaseGenerationRequest request = sampleRequest();
        when(geminiClient.generateStructuredJson(anyString(), anyString()))
                .thenReturn("{\"broken\": true}");

        expectThrows(InvalidAgentOutputException.class, () -> agent.analyzeAndGenerate(request));
        verify(geminiClient, times(2)).generateStructuredJson(anyString(), anyString());
    }

    private TestCaseGenerationRequest sampleRequest() {
        return new TestCaseGenerationRequest(
                "User Login",
                "As a registered user, I want to log in with email and password and lock the account after 5 failed attempts.",
                "OWASP security rules apply",
                List.of(TestType.values()));
    }

    private String validPayload() {
        return """
                {
                  "featureName": "User Login",
                  "requirementSummary": "Login with lockout after 5 failed attempts.",
                  "explicitRequirements": [
                    "Users authenticate with email and password",
                    "Account locks after 5 failed attempts"
                  ],
                  "assumptions": [
                    "Lockout lasts 15 minutes unless admin unlocks"
                  ],
                  "missingAcceptanceCriteria": [
                    {
                      "gapId": "AC-GAP-001",
                      "missingCriterion": "Lockout duration is not specified",
                      "riskImpact": "Users could be locked out indefinitely",
                      "clarifyingQuestion": "How long should the account remain locked?"
                    }
                  ],
                  "testCases": [
                    {
                      "testCaseId": "TC-001",
                      "testScenario": "Valid login succeeds",
                      "preconditions": "Active account exists",
                      "testSteps": ["Enter valid credentials", "Submit"],
                      "testData": "alice@example.com / ValidPass!1",
                      "expectedResult": "User enters dashboard",
                      "priority": "HIGH",
                      "testType": "POSITIVE"
                    },
                    {
                      "testCaseId": "TC-002",
                      "testScenario": "Wrong password fails",
                      "preconditions": "Active account exists",
                      "testSteps": ["Enter wrong password", "Submit"],
                      "testData": "alice@example.com / BadPass",
                      "expectedResult": "Authentication error shown",
                      "priority": "HIGH",
                      "testType": "NEGATIVE"
                    },
                    {
                      "testCaseId": "TC-003",
                      "testScenario": "5th failed attempt locks account",
                      "preconditions": "4 failed attempts already recorded",
                      "testSteps": ["Submit 5th invalid password"],
                      "testData": "attempt=5",
                      "expectedResult": "Account enters locked state",
                      "priority": "HIGH",
                      "testType": "BOUNDARY_VALUE"
                    },
                    {
                      "testCaseId": "TC-004",
                      "testScenario": "Successful login resets failed counter",
                      "preconditions": "2 prior failed attempts",
                      "testSteps": ["Log in successfully", "Log out", "Fail twice"],
                      "testData": "alice@example.com",
                      "expectedResult": "Account remains unlocked",
                      "priority": "MEDIUM",
                      "testType": "FUNCTIONAL"
                    },
                    {
                      "testCaseId": "TC-005",
                      "testScenario": "SQL injection payload in email is blocked",
                      "preconditions": "Login page open",
                      "testSteps": ["Submit SQLi payload in email"],
                      "testData": "' OR 1=1 --",
                      "expectedResult": "Request rejected safely with no auth bypass",
                      "priority": "HIGH",
                      "testType": "SECURITY"
                    }
                  ]
                }
                """;
    }
}
