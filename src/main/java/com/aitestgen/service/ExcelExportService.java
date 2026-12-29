package com.aitestgen.service;

import com.aitestgen.exception.ExcelExportException;
import com.aitestgen.model.MissingAcceptanceCriterion;
import com.aitestgen.model.Priority;
import com.aitestgen.model.TestCase;
import com.aitestgen.model.TestCaseGenerationResponse;
import com.aitestgen.validator.TestCaseOutputValidator;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Exports validated AI-generated test cases, explicit requirements, assumptions,
 * and missing acceptance criteria to a styled multi-sheet {@code .xlsx} workbook using Apache POI.
 */
@Service
public class ExcelExportService {

    private static final Logger log = LoggerFactory.getLogger(ExcelExportService.class);

    public static final String TEST_CASES_SHEET = "Test Cases";
    public static final String ANALYSIS_SHEET = "Requirements & Gaps";

    private static final String[] TEST_CASE_HEADERS = {
        "Test Case ID",
        "Test Scenario",
        "Preconditions",
        "Test Steps",
        "Test Data",
        "Expected Result",
        "Priority",
        "Test Type"
    };

    private static final int[] TEST_CASE_COLUMN_WIDTHS = {
        16, 36, 30, 48, 30, 40, 14, 18
    };

    private final TestCaseOutputValidator outputValidator;

    public ExcelExportService(TestCaseOutputValidator outputValidator) {
        this.outputValidator = outputValidator;
    }

    /**
     * Validates the response payload and builds an {@code .xlsx} workbook in memory.
     *
     * @param response generated response to export
     * @return raw bytes of the generated Excel file
     */
    public byte[] exportToExcel(TestCaseGenerationResponse response) {
        // Requirement 17: Always validate structured output before exporting.
        outputValidator.validateResponse(response, null);

        log.info("Exporting {} test cases for feature='{}' to Excel (.xlsx)",
                response.getTestCases().size(), response.getFeatureName());

        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

            CellStyle headerStyle = createHeaderStyle(workbook);
            CellStyle sectionTitleStyle = createSectionTitleStyle(workbook);
            CellStyle bodyStyle = createBodyStyle(workbook);
            CellStyle centeredStyle = createCenteredBodyStyle(workbook);
            CellStyle highPriorityStyle = createPriorityStyle(workbook, IndexedColors.ROSE);
            CellStyle mediumPriorityStyle = createPriorityStyle(workbook, IndexedColors.LIGHT_YELLOW);
            CellStyle lowPriorityStyle = createPriorityStyle(workbook, IndexedColors.LIGHT_GREEN);

            buildTestCasesSheet(
                    workbook,
                    response.getTestCases(),
                    headerStyle,
                    bodyStyle,
                    centeredStyle,
                    highPriorityStyle,
                    mediumPriorityStyle,
                    lowPriorityStyle);

            buildAnalysisSheet(workbook, response, headerStyle, sectionTitleStyle, bodyStyle);

            workbook.write(outputStream);
            byte[] bytes = outputStream.toByteArray();
            log.info("Excel export completed ({} bytes)", bytes.length);
            return bytes;
        } catch (IOException ex) {
            log.error("Failed to create Excel workbook: {}", ex.getMessage(), ex);
            throw new ExcelExportException("Failed to generate Excel workbook.", ex);
        }
    }

    public String buildSafeFileName(String featureName) {
        String base = (featureName == null || featureName.isBlank()) ? "test-cases" : featureName.trim();
        String sanitized = base.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (sanitized.isBlank()) {
            sanitized = "test-cases";
        }
        return sanitized + "-test-cases.xlsx";
    }

    private void buildTestCasesSheet(
            XSSFWorkbook workbook,
            List<TestCase> testCases,
            CellStyle headerStyle,
            CellStyle bodyStyle,
            CellStyle centeredStyle,
            CellStyle highPriorityStyle,
            CellStyle mediumPriorityStyle,
            CellStyle lowPriorityStyle) {

        Sheet sheet = workbook.createSheet(TEST_CASES_SHEET);

        Row headerRow = sheet.createRow(0);
        headerRow.setHeightInPoints(26f);
        for (int col = 0; col < TEST_CASE_HEADERS.length; col++) {
            Cell cell = headerRow.createCell(col);
            cell.setCellValue(TEST_CASE_HEADERS[col]);
            cell.setCellStyle(headerStyle);
            sheet.setColumnWidth(col, TEST_CASE_COLUMN_WIDTHS[col] * 256);
        }

        int rowIdx = 1;
        for (TestCase tc : testCases) {
            Row row = sheet.createRow(rowIdx++);
            createCell(row, 0, tc.getTestCaseId(), centeredStyle);
            createCell(row, 1, tc.getTestScenario(), bodyStyle);
            createCell(row, 2, tc.getPreconditions(), bodyStyle);
            createCell(row, 3, formatNumberedSteps(tc.getTestSteps()), bodyStyle);
            createCell(row, 4, tc.getTestData(), bodyStyle);
            createCell(row, 5, tc.getExpectedResult(), bodyStyle);

            CellStyle priorityStyle = resolvePriorityStyle(
                    tc.getPriority(), highPriorityStyle, mediumPriorityStyle, lowPriorityStyle, centeredStyle);
            createCell(row, 6, tc.getPriority().getDisplayName(), priorityStyle);
            createCell(row, 7, tc.getTestType().getDisplayName(), centeredStyle);
        }

        sheet.createFreezePane(0, 1);
        if (!testCases.isEmpty()) {
            sheet.setAutoFilter(new CellRangeAddress(0, testCases.size(), 0, TEST_CASE_HEADERS.length - 1));
        }
    }

    private void buildAnalysisSheet(
            XSSFWorkbook workbook,
            TestCaseGenerationResponse response,
            CellStyle headerStyle,
            CellStyle sectionTitleStyle,
            CellStyle bodyStyle) {

        Sheet sheet = workbook.createSheet(ANALYSIS_SHEET);
        sheet.setColumnWidth(0, 22 * 256);
        sheet.setColumnWidth(1, 46 * 256);
        sheet.setColumnWidth(2, 38 * 256);
        sheet.setColumnWidth(3, 46 * 256);

        int rowIdx = 0;

        // Overview block
        rowIdx = addSectionBanner(sheet, rowIdx, "Requirement Analysis Overview", sectionTitleStyle);
        rowIdx = addKeyValueRow(sheet, rowIdx, "Feature / Module", response.getFeatureName(), bodyStyle);
        rowIdx = addKeyValueRow(sheet, rowIdx, "Summary", response.getRequirementSummary(), bodyStyle);
        if (response.getModelUsed() != null && !response.getModelUsed().isBlank()) {
            rowIdx = addKeyValueRow(sheet, rowIdx, "Gemini Model", response.getModelUsed(), bodyStyle);
        }
        if (response.getGeneratedAt() != null) {
            rowIdx = addKeyValueRow(sheet, rowIdx, "Generated At (UTC)", response.getGeneratedAt().toString(), bodyStyle);
        }
        rowIdx++;

        // Explicit Requirements section
        rowIdx = addSectionBanner(sheet, rowIdx, "Explicit Requirements (Stated in Input)", sectionTitleStyle);
        int reqCounter = 1;
        for (String req : response.getExplicitRequirements()) {
            rowIdx = addKeyValueRow(sheet, rowIdx, "REQ-" + String.format("%03d", reqCounter++), req, bodyStyle);
        }
        rowIdx++;

        // Assumptions section (strictly separated from Explicit Requirements)
        rowIdx = addSectionBanner(
                sheet,
                rowIdx,
                "Assumptions (Inferred by AI Agent - Distinct from Stated Requirements)",
                sectionTitleStyle);
        if (response.getAssumptions().isEmpty()) {
            rowIdx = addKeyValueRow(sheet, rowIdx, "Note", "No additional assumptions recorded.", bodyStyle);
        } else {
            int assumptionCounter = 1;
            for (String assumption : response.getAssumptions()) {
                rowIdx = addKeyValueRow(
                        sheet,
                        rowIdx,
                        "ASM-" + String.format("%03d", assumptionCounter++),
                        assumption,
                        bodyStyle);
            }
        }
        rowIdx++;

        // Missing Acceptance Criteria table
        rowIdx = addSectionBanner(sheet, rowIdx, "Missing Acceptance Criteria & Clarifying Questions", sectionTitleStyle);
        Row gapHeader = sheet.createRow(rowIdx++);
        gapHeader.setHeightInPoints(24f);
        String[] gapColumns = {"Gap ID", "Missing Acceptance Criterion", "Risk Impact", "Clarifying Question"};
        for (int col = 0; col < gapColumns.length; col++) {
            createCell(gapHeader, col, gapColumns[col], headerStyle);
        }

        if (response.getMissingAcceptanceCriteria().isEmpty()) {
            Row emptyRow = sheet.createRow(rowIdx);
            createCell(emptyRow, 0, "NONE", bodyStyle);
            createCell(emptyRow, 1, "No missing acceptance criteria reported.", bodyStyle);
            createCell(emptyRow, 2, "N/A", bodyStyle);
            createCell(emptyRow, 3, "N/A", bodyStyle);
        } else {
            for (MissingAcceptanceCriterion gap : response.getMissingAcceptanceCriteria()) {
                Row row = sheet.createRow(rowIdx++);
                createCell(row, 0, gap.getGapId(), bodyStyle);
                createCell(row, 1, gap.getMissingCriterion(), bodyStyle);
                createCell(row, 2, gap.getRiskImpact(), bodyStyle);
                createCell(row, 3, gap.getClarifyingQuestion(), bodyStyle);
            }
        }
    }

    private int addSectionBanner(Sheet sheet, int rowIdx, String title, CellStyle style) {
        Row row = sheet.createRow(rowIdx);
        row.setHeightInPoints(24f);
        Cell cell = row.createCell(0);
        cell.setCellValue(title);
        cell.setCellStyle(style);
        for (int col = 1; col <= 3; col++) {
            row.createCell(col).setCellStyle(style);
        }
        sheet.addMergedRegion(new CellRangeAddress(rowIdx, rowIdx, 0, 3));
        return rowIdx + 1;
    }

    private int addKeyValueRow(Sheet sheet, int rowIdx, String label, String value, CellStyle bodyStyle) {
        Row row = sheet.createRow(rowIdx);
        createCell(row, 0, label, bodyStyle);
        createCell(row, 1, value, bodyStyle);
        for (int col = 2; col <= 3; col++) {
            row.createCell(col).setCellStyle(bodyStyle);
        }
        sheet.addMergedRegion(new CellRangeAddress(rowIdx, rowIdx, 1, 3));
        return rowIdx + 1;
    }

    private void createCell(Row row, int col, String value, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value == null ? "" : value);
        cell.setCellStyle(style);
    }

    private String formatNumberedSteps(List<String> steps) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < steps.size(); i++) {
            String step = steps.get(i).trim();
            // Avoid double-numbering if Gemini already prefixed "1. "
            if (step.matches("^\\d+[.)]\\s+.*")) {
                sb.append(step);
            } else {
                sb.append(i + 1).append(". ").append(step);
            }
            if (i < steps.size() - 1) {
                sb.append("\n");
            }
        }
        return sb.toString();
    }

    private CellStyle resolvePriorityStyle(
            Priority priority,
            CellStyle highStyle,
            CellStyle mediumStyle,
            CellStyle lowStyle,
            CellStyle fallback) {
        if (priority == null) {
            return fallback;
        }
        return switch (priority) {
            case HIGH -> highStyle;
            case MEDIUM -> mediumStyle;
            case LOW -> lowStyle;
        };
    }

    private CellStyle createHeaderStyle(XSSFWorkbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        font.setColor(IndexedColors.WHITE.getIndex());
        font.setFontHeightInPoints((short) 11);
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        applyThinBorders(style);
        return style;
    }

    private CellStyle createSectionTitleStyle(XSSFWorkbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        font.setColor(IndexedColors.DARK_BLUE.getIndex());
        font.setFontHeightInPoints((short) 11);
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.PALE_BLUE.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.LEFT);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        applyThinBorders(style);
        return style;
    }

    private CellStyle createBodyStyle(XSSFWorkbook workbook) {
        CellStyle style = workbook.createCellStyle();
        style.setWrapText(true);
        style.setVerticalAlignment(VerticalAlignment.TOP);
        style.setAlignment(HorizontalAlignment.LEFT);
        applyThinBorders(style);
        return style;
    }

    private CellStyle createCenteredBodyStyle(XSSFWorkbook workbook) {
        CellStyle style = createBodyStyle(workbook);
        style.setAlignment(HorizontalAlignment.CENTER);
        return style;
    }

    private CellStyle createPriorityStyle(XSSFWorkbook workbook, IndexedColors fillColor) {
        CellStyle style = createCenteredBodyStyle(workbook);
        Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
        style.setFillForegroundColor(fillColor.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return style;
    }

    private void applyThinBorders(CellStyle style) {
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
    }
}
