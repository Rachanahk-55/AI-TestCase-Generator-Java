package com.aitestgen.controller;

import com.aitestgen.agent.TestCaseGeneratorAgent;
import com.aitestgen.model.TestCaseGenerationRequest;
import com.aitestgen.model.TestCaseGenerationResponse;
import com.aitestgen.service.ExcelExportService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST API endpoints for generating AI test cases and exporting validated results to Excel.
 */
@RestController
@RequestMapping("/api/test-cases")
public class TestCaseApiController {

    private static final Logger log = LoggerFactory.getLogger(TestCaseApiController.class);
    private static final MediaType XLSX_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final TestCaseGeneratorAgent agent;
    private final ExcelExportService excelExportService;

    public TestCaseApiController(
            TestCaseGeneratorAgent agent,
            ExcelExportService excelExportService) {
        this.agent = agent;
        this.excelExportService = excelExportService;
    }

    /**
     * Analyzes software requirements using the AI agent, validates Gemini's structured JSON output,
     * and returns requirements, assumptions, missing acceptance criteria, and test cases.
     */
    @PostMapping(value = "/generate", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<TestCaseGenerationResponse> generateTestCases(
            @Valid @RequestBody TestCaseGenerationRequest request) {
        log.info("POST /api/test-cases/generate received for feature='{}'", request.getFeatureName());
        TestCaseGenerationResponse response = agent.analyzeAndGenerate(request);
        return ResponseEntity.ok(response);
    }

    /**
     * Re-validates the structured output and streams a styled {@code .xlsx} workbook using Apache POI.
     */
    @PostMapping(value = "/export", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<byte[]> exportToExcel(@RequestBody TestCaseGenerationResponse response) {
        log.info("POST /api/test-cases/export received for feature='{}'",
                response != null ? response.getFeatureName() : "null");

        byte[] excelBytes = excelExportService.exportToExcel(response);
        String fileName = excelExportService.buildSafeFileName(response.getFeatureName());

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(XLSX_MEDIA_TYPE);
        headers.setContentDisposition(ContentDisposition.attachment().filename(fileName).build());
        headers.setContentLength(excelBytes.length);

        return ResponseEntity.ok()
                .headers(headers)
                .body(excelBytes);
    }
}
