package com.aitestgen.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aitestgen.agent.TestCaseGeneratorAgent;
import com.aitestgen.client.GeminiClient;
import com.aitestgen.exception.GeminiConfigurationException;
import com.aitestgen.model.MissingAcceptanceCriterion;
import com.aitestgen.model.Priority;
import com.aitestgen.model.TestCase;
import com.aitestgen.model.TestCaseGenerationRequest;
import com.aitestgen.model.TestCaseGenerationResponse;
import com.aitestgen.model.TestType;
import com.aitestgen.service.ExcelExportService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.testng.AbstractTestNGSpringContextTests;
import org.springframework.test.web.servlet.MockMvc;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

@SpringBootTest
@AutoConfigureMockMvc
public class TestCaseApiControllerTest extends AbstractTestNGSpringContextTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private TestCaseGeneratorAgent agent;

    @MockitoBean
    private ExcelExportService excelExportService;

    @MockitoBean
    private GeminiClient geminiClient;

    @BeforeMethod
    public void resetMocks() {
        reset(agent, excelExportService, geminiClient);
    }

    @Test(description = "GET / should render the Bootstrap web interface")
    public void shouldRenderHomePage() throws Exception {
        when(geminiClient.isConfigured()).thenReturn(true);
        when(geminiClient.getModelName()).thenReturn("gemini-3.8-flash");

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("AI-TestCase-Generator-Java")))
                .andExpect(content().string(containsString("Export to Excel")));
    }

    @Test(description = "POST /api/test-cases/generate should return 200 OK with validated test cases")
    public void shouldGenerateTestCasesSuccessfully() throws Exception {
        TestCaseGenerationRequest request = new TestCaseGenerationRequest(
                "Password Reset",
                "As a user, I want to request a password reset email with a link that expires after 15 minutes.",
                "Web application",
                List.of(TestType.POSITIVE, TestType.SECURITY));

        when(agent.analyzeAndGenerate(any(TestCaseGenerationRequest.class)))
                .thenReturn(sampleResponse());

        mockMvc.perform(post("/api/test-cases/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.featureName").value("Password Reset"))
                .andExpect(jsonPath("$.explicitRequirements[0]").isNotEmpty())
                .andExpect(jsonPath("$.assumptions[0]").isNotEmpty())
                .andExpect(jsonPath("$.missingAcceptanceCriteria[0].gapId").value("AC-GAP-001"))
                .andExpect(jsonPath("$.testCases[0].testCaseId").value("TC-001"));
    }

    @Test(description = "POST /api/test-cases/generate should return 400 Bad Request when requirements are too short")
    public void shouldRejectInvalidInputWith400() throws Exception {
        TestCaseGenerationRequest invalid = new TestCaseGenerationRequest(
                "A",
                "Too short",
                "",
                List.of());

        mockMvc.perform(post("/api/test-cases/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Input Validation Failed"))
                .andExpect(jsonPath("$.details").isArray());
    }

    @Test(description = "POST /api/test-cases/generate should return 503 when GEMINI_API_KEY is missing")
    public void shouldReturn503WhenApiKeyMissing() throws Exception {
        TestCaseGenerationRequest request = new TestCaseGenerationRequest(
                "Password Reset",
                "As a user, I want to request a password reset email with a link that expires after 15 minutes.",
                "",
                List.of(TestType.POSITIVE));

        when(agent.analyzeAndGenerate(any(TestCaseGenerationRequest.class)))
                .thenThrow(new GeminiConfigurationException("GEMINI_API_KEY environment variable is not set."));

        mockMvc.perform(post("/api/test-cases/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").value("Gemini API Not Configured"));
    }

    @Test(description = "POST /api/test-cases/export should stream an Excel attachment")
    public void shouldExportExcelFile() throws Exception {
        TestCaseGenerationResponse response = sampleResponse();
        byte[] fakeXlsx = new byte[] {0x50, 0x4B, 0x03, 0x04};

        when(excelExportService.exportToExcel(any(TestCaseGenerationResponse.class))).thenReturn(fakeXlsx);
        when(excelExportService.buildSafeFileName("Password Reset")).thenReturn("password-reset-test-cases.xlsx");

        mockMvc.perform(post("/api/test-cases/export")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(response)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("password-reset-test-cases.xlsx")))
                .andExpect(content().bytes(fakeXlsx));
    }

    private TestCaseGenerationResponse sampleResponse() {
        TestCaseGenerationResponse response = new TestCaseGenerationResponse();
        response.setFeatureName("Password Reset");
        response.setRequirementSummary("Reset password via time-limited email link.");
        response.setExplicitRequirements(List.of("Reset link expires after 15 minutes"));
        response.setAssumptions(List.of("Reset tokens are single-use"));
        response.setMissingAcceptanceCriteria(List.of(
                new MissingAcceptanceCriterion(
                        "AC-GAP-001",
                        "Rate limit for reset email requests is not defined",
                        "Email flooding or abuse",
                        "How many reset requests per hour should be allowed per account?")));
        response.setTestCases(List.of(
                new TestCase(
                        "TC-001",
                        "Request password reset for registered email",
                        "User account exists",
                        List.of("Open Forgot Password page", "Submit registered email"),
                        "email=user@example.com",
                        "Reset email sent with token valid for 15 minutes",
                        Priority.HIGH,
                        TestType.POSITIVE)));
        response.setModelUsed("gemini-3.8-flash");
        response.setGeneratedAt(Instant.now());
        return response;
    }
}
