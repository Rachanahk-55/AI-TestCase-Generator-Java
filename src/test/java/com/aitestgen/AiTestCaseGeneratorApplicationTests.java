package com.aitestgen;

import static org.testng.Assert.assertNotNull;

import com.aitestgen.agent.TestCaseGeneratorAgent;
import com.aitestgen.service.ExcelExportService;
import com.aitestgen.validator.TestCaseOutputValidator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.testng.AbstractTestNGSpringContextTests;
import org.testng.annotations.Test;

/**
 * Verifies that the entire Spring Boot application context boots cleanly under TestNG
 * even when no real GEMINI_API_KEY environment variable is set.
 */
@SpringBootTest
public class AiTestCaseGeneratorApplicationTests extends AbstractTestNGSpringContextTests {

    @Autowired
    private TestCaseGeneratorAgent agent;

    @Autowired
    private TestCaseOutputValidator outputValidator;

    @Autowired
    private ExcelExportService excelExportService;

    @Test(description = "Spring Boot context should wire core agent, validator, and Excel export beans")
    public void contextLoadsCoreBeans() {
        assertNotNull(agent, "TestCaseGeneratorAgent bean should be initialized");
        assertNotNull(outputValidator, "TestCaseOutputValidator bean should be initialized");
        assertNotNull(excelExportService, "ExcelExportService bean should be initialized");
    }
}
