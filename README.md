# AI-TestCase-Generator-Java

An AI-powered **Test Case Generator Agent** built with **Java 17**, **Spring Boot 3**, **Google Gemini API** (official `google-genai` Java SDK), **Bootstrap 5**, **Apache POI**, and **TestNG**.

Enter software requirements or user stories into the web interface, and the AI agent will:
1. Extract **Explicit Requirements** strictly from your input.
2. Clearly separate **Assumptions** inferred by the AI from stated requirements.
3. Identify **Missing Acceptance Criteria** with risk impact and clarifying questions for Product Owners / BAs.
4. Generate structured test cases across **Positive**, **Negative**, **Boundary Value**, **Functional**, and **Security** categories with all 8 mandatory QA fields.
5. **Strictly validate** Gemini's structured JSON output (and self-repair if needed) before displaying it in the UI or exporting it to Excel (`.xlsx`).

---

## Architecture Overview

```text
Browser (Bootstrap 5 + Thymeleaf UI)
        │
        ├── GET  /                       ──▶ WebViewController ──▶ templates/index.html
        ├── POST /api/test-cases/generate ─▶ TestCaseApiController (@Valid input check)
        │                                          │
        │                                          ▼
        │                                   TestCaseGeneratorAgent
        │                                     1. TestCasePromptBuilder (System + User Prompt)
        │                                     2. GoogleGeminiClient (Gemini API + JSON Schema)
        │                                     3. TestCaseOutputValidator (Schema + QA Rules)
        │                                     4. Self-Repair retry loop if validation fails
        │
        └── POST /api/test-cases/export   ─▶ TestCaseApiController
                                                   │
                                                   ▼
                                            ExcelExportService
                                              1. Re-validates payload via TestCaseOutputValidator
                                              2. Generates styled 2-sheet .xlsx via Apache POI
```

---

## Project Structure

```text
AI-TestCase-Generator-Java/
├── .agents/
│   └── agents/
│       └── test-case-designer.md                 # Reusable Antigravity custom agent
├── .env.example                                  # Environment variable template (safe to commit)
├── .gitignore                                    # Ignores .env, local secrets, target/, IDE files
├── pom.xml                                       # Maven dependencies (Spring Boot, Gemini SDK, POI, TestNG)
├── README.md
└── src/
    ├── main/
    │   ├── java/com/aitestgen/
    │   │   ├── AiTestCaseGeneratorApplication.java
    │   │   ├── agent/
    │   │   │   ├── TestCaseGeneratorAgent.java   # Analyze -> Generate -> Validate -> Repair agent
    │   │   │   └── TestCasePromptBuilder.java    # Prompt engineering & self-repair prompts
    │   │   ├── client/
    │   │   │   ├── GeminiClient.java             # Mockable interface over Gemini API
    │   │   │   ├── GeminiResponseSchema.java     # Strict JSON Schema enforced on Gemini output
    │   │   │   └── GoogleGeminiClient.java       # Official Google Gen AI Java SDK client
    │   │   ├── config/
    │   │   │   └── GeminiProperties.java         # Type-safe env var binding (masks key in logs)
    │   │   ├── controller/
    │   │   │   ├── TestCaseApiController.java    # REST endpoints (/generate, /export)
    │   │   │   └── WebViewController.java        # Serves Thymeleaf web page (/)
    │   │   ├── exception/
    │   │   │   ├── ExcelExportException.java
    │   │   │   ├── GeminiApiException.java
    │   │   │   ├── GeminiConfigurationException.java
    │   │   │   ├── GlobalExceptionHandler.java   # Centralized @RestControllerAdvice error mapping
    │   │   │   └── InvalidAgentOutputException.java
    │   │   ├── model/
    │   │   │   ├── ApiErrorResponse.java
    │   │   │   ├── MissingAcceptanceCriterion.java
    │   │   │   ├── Priority.java
    │   │   │   ├── TestCase.java
    │   │   │   ├── TestCaseGenerationRequest.java
    │   │   │   ├── TestCaseGenerationResponse.java
    │   │   │   └── TestType.java
    │   │   ├── service/
    │   │   │   └── ExcelExportService.java       # Multi-sheet Apache POI .xlsx exporter
    │   │   └── validator/
    │   │       └── TestCaseOutputValidator.java  # Strict validation before display or export
    │   └── resources/
    │       ├── application.yml                   # Spring Boot & Gemini env var bindings
    │       ├── static/css/styles.css
    │       ├── static/js/app.js
    │       └── templates/index.html              # Responsive Bootstrap 5 UI
    └── test/
        ├── java/com/aitestgen/
        │   ├── AiTestCaseGeneratorApplicationTests.java
        │   ├── agent/TestCaseGeneratorAgentTest.java
        │   ├── controller/TestCaseApiControllerTest.java
        │   ├── service/ExcelExportServiceTest.java
        │   └── validator/TestCaseOutputValidatorTest.java
        └── resources/
            └── testng.xml                        # TestNG suite definition
```

---

## Prerequisites

- **Java 17** or higher (JDK 17+)
- **Apache Maven 3.9+**
- A **Google Gemini API Key** from [Google AI Studio](https://aistudio.google.com/apikey)

---

## Setup & Running Locally

### 1. Configure Environment Variables (Never Commit API Keys!)

Set `GEMINI_API_KEY` in your shell before starting the app. See `.env.example` for all supported variables.

**Windows PowerShell:**
```powershell
$env:GEMINI_API_KEY = "your_actual_gemini_api_key"
# Optional: override the default model (default: gemini-3.8-flash)
$env:GEMINI_MODEL = "gemini-3.8-flash"
```

**Windows Command Prompt (CMD):**
```cmd
set GEMINI_API_KEY=your_actual_gemini_api_key
```

**macOS / Linux:**
```bash
export GEMINI_API_KEY="your_actual_gemini_api_key"
```

> **Security Note:** `.gitignore` ignores `.env`, `.env.*`, and `application-local.yml`. Never hardcode your API key in `application.yml` or Java source files.

### 2. Run the TestNG Test Suite (No API Key Required)

All unit, validator, Apache POI, and Spring MockMvc tests run through `src/test/resources/testng.xml` with `GeminiClient` mocked (completely offline):

```bash
mvn test
```

### 3. Start the Spring Boot Application

```bash
mvn spring-boot:run
```

Open your browser at: **http://localhost:8080**

---

## REST API Reference

### `POST /api/test-cases/generate`
Analyzes requirements via Gemini, validates the structured JSON output, and returns the analysis and test cases.

```json
{
  "featureName": "User Authentication & Account Lockout",
  "requirements": "As a registered user, I want to log in using email and password. Lock the account for 15 minutes after 5 failed attempts.",
  "additionalContext": "Public web portal following OWASP guidelines",
  "testTypes": ["POSITIVE", "NEGATIVE", "BOUNDARY_VALUE", "FUNCTIONAL", "SECURITY"]
}
```

### `POST /api/test-cases/export`
Accepts the validated `TestCaseGenerationResponse` JSON, re-runs `TestCaseOutputValidator`, and returns a styled `.xlsx` file with two sheets:
- **`Test Cases`** — All 8 mandatory columns with frozen header, auto-filter, wrapped steps, and color-coded priorities.
- **`Requirements & Gaps`** — Feature overview, **Explicit Requirements**, **Assumptions**, and **Missing Acceptance Criteria**.

---

## Reusable Antigravity Custom Agent (`test-case-designer`)

This repository includes a reusable Antigravity custom agent at:
`.agents/agents/test-case-designer.md`

It can be invoked in Antigravity whenever you want an AI QA Architect to review a feature spec, surface missing acceptance criteria, separate assumptions from stated requirements, and draft test cases directly inside your IDE/workspace.

---

## Quick Guide for Selenium Java & TestNG Engineers

If you already know Selenium + TestNG, Spring Boot and AI Agents map cleanly to concepts you already use:

| Selenium / TestNG Concept | Spring Boot / AI Agent Equivalent in This Project |
| :--- | :--- |
| `testng.xml` / `config.properties` | `application.yml` + `GeminiProperties.java` |
| `WebDriver` interface + `ChromeDriver` | `GeminiClient` interface + `GoogleGeminiClient` |
| Page Object / Utility classes | `@Service` / `@Component` beans (`TestCaseGeneratorAgent`, `ExcelExportService`) |
| Manually calling `new LoginPage(driver)` | Spring **Dependency Injection** (constructor injection wires beans automatically) |
| TestNG `@Test`, `@BeforeMethod`, `Assert` | Same TestNG annotations + `AbstractTestNGSpringContextTests` for Spring Boot tests |
| UI HTML assertions | `MockMvc` in `TestCaseApiControllerTest` (tests HTTP routes without launching Chrome) |
| Reading/writing Excel test data with POI | `ExcelExportService` writes styled `.xlsx` sheets using `XSSFWorkbook` |
