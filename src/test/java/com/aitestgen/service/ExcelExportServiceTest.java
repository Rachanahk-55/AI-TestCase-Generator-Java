package com.aitestgen.service;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.expectThrows;

import com.aitestgen.exception.InvalidAgentOutputException;
import com.aitestgen.model.MissingAcceptanceCriterion;
import com.aitestgen.model.Priority;
import com.aitestgen.model.TestCase;
import com.aitestgen.model.TestCaseGenerationResponse;
import com.aitestgen.model.TestType;
import com.aitestgen.validator.TestCaseOutputValidator;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.List;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

public class ExcelExportServiceTest {

    private ExcelExportService excelExportService;

    @BeforeMethod
    public void setUp() {
        TestCaseOutputValidator validator = new TestCaseOutputValidator(
                new ObjectMapper(),
                Validation.buildDefaultValidatorFactory().getValidator());
        excelExportService = new ExcelExportService(validator);
    }

    @Test(description = "Should export validated response to a two-sheet Apache POI .xlsx workbook")
    public void shouldExportValidWorkbookWithExpectedSheetsAndColumns() throws Exception {
        TestCaseGenerationResponse response = buildValidResponse();

        byte[] excelBytes = excelExportService.exportToExcel(response);

        assertTrue(excelBytes.length > 0, "Generated Excel bytes must not be empty");

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(excelBytes))) {
            assertEquals(workbook.getNumberOfSheets(), 2);

            Sheet tcSheet = workbook.getSheet(ExcelExportService.TEST_CASES_SHEET);
            assertNotNull(tcSheet);

            Row headerRow = tcSheet.getRow(0);
            assertEquals(headerRow.getCell(0).getStringCellValue(), "Test Case ID");
            assertEquals(headerRow.getCell(1).getStringCellValue(), "Test Scenario");
            assertEquals(headerRow.getCell(2).getStringCellValue(), "Preconditions");
            assertEquals(headerRow.getCell(3).getStringCellValue(), "Test Steps");
            assertEquals(headerRow.getCell(4).getStringCellValue(), "Test Data");
            assertEquals(headerRow.getCell(5).getStringCellValue(), "Expected Result");
            assertEquals(headerRow.getCell(6).getStringCellValue(), "Priority");
            assertEquals(headerRow.getCell(7).getStringCellValue(), "Test Type");

            Row firstDataRow = tcSheet.getRow(1);
            assertEquals(firstDataRow.getCell(0).getStringCellValue(), "TC-001");
            assertTrue(firstDataRow.getCell(3).getStringCellValue().contains("1. Open checkout"));
            assertEquals(firstDataRow.getCell(6).getStringCellValue(), "High");
            assertEquals(firstDataRow.getCell(7).getStringCellValue(), "Positive");

            Sheet analysisSheet = workbook.getSheet(ExcelExportService.ANALYSIS_SHEET);
            assertNotNull(analysisSheet);
            assertTrue(analysisSheet.getPhysicalNumberOfRows() > 6);
        }
    }

    @Test(description = "Should refuse to export invalid/incomplete structured output")
    public void shouldRejectInvalidPayloadBeforeExport() {
        TestCaseGenerationResponse invalid = buildValidResponse();
        invalid.setTestCases(List.of());

        expectThrows(InvalidAgentOutputException.class, () -> excelExportService.exportToExcel(invalid));
    }

    @Test(description = "Should sanitize feature names into safe .xlsx filenames")
    public void shouldBuildSafeFileName() {
        assertEquals(
                excelExportService.buildSafeFileName("User Login / MFA & Lockout!"),
                "user-login-mfa-lockout-test-cases.xlsx");
    }

    private TestCaseGenerationResponse buildValidResponse() {
        TestCaseGenerationResponse response = new TestCaseGenerationResponse();
        response.setFeatureName("Coupon Checkout");
        response.setRequirementSummary("Apply percentage promo codes to eligible orders.");
        response.setExplicitRequirements(List.of("Minimum subtotal is $25.00"));
        response.setAssumptions(List.of("Discounts apply before tax calculation"));
        response.setMissingAcceptanceCriteria(List.of(
                new MissingAcceptanceCriterion(
                        "AC-GAP-001",
                        "Rounding rule for fractional cents is missing",
                        "Potential 1-cent billing discrepancy",
                        "Should discounts round half-up to nearest cent?")));
        response.setTestCases(List.of(
                new TestCase(
                        "TC-001",
                        "Apply valid 20% promo code on $50 order",
                        "Cart contains items totaling $50.00",
                        List.of("Open checkout", "Enter SAVE20", "Click Apply"),
                        "code=SAVE20, subtotal=$50.00",
                        "Order subtotal updates to $40.00",
                        Priority.HIGH,
                        TestType.POSITIVE)));
        response.setModelUsed("gemini-3.8-flash");
        response.setGeneratedAt(Instant.now());
        return response;
    }
}
