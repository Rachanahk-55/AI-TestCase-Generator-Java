(() => {
    "use strict";

    const SAMPLES = {
        login: {
            featureName: "User Authentication & Account Lockout",
            additionalContext: "Public web portal backed by REST APIs; OWASP authentication best practices apply.",
            requirements:
                "As a registered customer, I want to log in with my email address and password so that I can access my account dashboard.\n"
                + "- Password must be 8 to 64 characters long and contain at least one uppercase letter, one number, and one special character.\n"
                + "- After 5 consecutive failed login attempts, the account must be temporarily locked for 15 minutes.\n"
                + "- Successful login redirects the user to /dashboard and creates an authenticated session."
        },
        checkout: {
            featureName: "E-Commerce Promo Code & Checkout",
            additionalContext: "PCI-DSS compliant checkout service with USD currency.",
            requirements:
                "As a shopper, I want to apply a promotional discount code during checkout so that my order total is reduced.\n"
                + "- Valid promo codes reduce the subtotal by 10% to 50% depending on the campaign.\n"
                + "- Only one promo code can be applied per order.\n"
                + "- Orders must have a minimum subtotal of $25.00 to qualify for any promo code.\n"
                + "- Expired or already-redeemed single-use codes must be rejected with a clear error message."
        }
    };

    const TYPE_LABELS = {
        POSITIVE: "Positive",
        NEGATIVE: "Negative",
        BOUNDARY_VALUE: "Boundary Value",
        FUNCTIONAL: "Functional",
        SECURITY: "Security"
    };

    const PRIORITY_LABELS = {
        HIGH: "High",
        MEDIUM: "Medium",
        LOW: "Low"
    };

    let currentResponse = null;

    const form = document.getElementById("generatorForm");
    const featureNameInput = document.getElementById("featureName");
    const additionalContextInput = document.getElementById("additionalContext");
    const requirementsInput = document.getElementById("requirements");
    const generateBtn = document.getElementById("generateBtn");
    const generateSpinner = document.getElementById("generateSpinner");
    const generateBtnText = document.getElementById("generateBtnText");
    const clearBtn = document.getElementById("clearBtn");
    const statusText = document.getElementById("statusText");

    const errorAlert = document.getElementById("errorAlert");
    const errorTitle = document.getElementById("errorTitle");
    const errorMessage = document.getElementById("errorMessage");
    const errorDetails = document.getElementById("errorDetails");

    const resultsSection = document.getElementById("resultsSection");
    const exportExcelBtn = document.getElementById("exportExcelBtn");
    const exportSpinner = document.getElementById("exportSpinner");

    const searchFilter = document.getElementById("searchFilter");
    const typeFilter = document.getElementById("typeFilter");
    const priorityFilter = document.getElementById("priorityFilter");

    document.querySelectorAll(".sample-btn").forEach((btn) => {
        btn.addEventListener("click", () => {
            const sample = SAMPLES[btn.dataset.sample];
            if (!sample) return;
            featureNameInput.value = sample.featureName;
            additionalContextInput.value = sample.additionalContext;
            requirementsInput.value = sample.requirements;
            hideError();
        });
    });

    clearBtn.addEventListener("click", () => {
        form.reset();
        document.querySelectorAll(".test-type-checkbox").forEach((cb) => {
            cb.checked = true;
        });
        currentResponse = null;
        resultsSection.classList.add("d-none");
        statusText.textContent = "";
        hideError();
    });

    form.addEventListener("submit", async (event) => {
        event.preventDefault();
        hideError();

        const selectedTypes = Array.from(document.querySelectorAll(".test-type-checkbox:checked"))
            .map((cb) => cb.value);

        const payload = {
            featureName: featureNameInput.value.trim(),
            requirements: requirementsInput.value.trim(),
            additionalContext: additionalContextInput.value.trim(),
            testTypes: selectedTypes
        };

        if (payload.featureName.length < 2) {
            showError("Input Validation Failed", "Feature name must be at least 2 characters long.", []);
            return;
        }
        if (payload.requirements.length < 20) {
            showError("Input Validation Failed", "Requirements must be at least 20 characters long.", []);
            return;
        }
        if (payload.testTypes.length === 0) {
            showError("Input Validation Failed", "Please select at least one test type.", []);
            return;
        }

        setLoadingState(true, "AI agent is analyzing requirements and validating structured output...");

        try {
            const response = await fetch("/api/test-cases/generate", {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify(payload)
            });

            if (!response.ok) {
                const errBody = await safeParseJson(response);
                showError(
                    errBody?.error || "Generation Failed",
                    errBody?.message || `Server returned HTTP ${response.status}.`,
                    errBody?.details || []
                );
                return;
            }

            currentResponse = await response.json();
            renderResults(currentResponse);
            statusText.textContent = `Generated ${currentResponse.testCases.length} validated test cases.`;
        } catch (err) {
            showError("Network Error", "Could not reach the Spring Boot backend.", [err.message]);
        } finally {
            setLoadingState(false);
        }
    });

    exportExcelBtn.addEventListener("click", async () => {
        if (!currentResponse) return;
        hideError();
        exportExcelBtn.disabled = true;
        exportSpinner.classList.remove("d-none");

        try {
            const response = await fetch("/api/test-cases/export", {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify(currentResponse)
            });

            if (!response.ok) {
                const errBody = await safeParseJson(response);
                showError(
                    errBody?.error || "Excel Export Failed",
                    errBody?.message || `Server returned HTTP ${response.status}.`,
                    errBody?.details || []
                );
                return;
            }

            const blob = await response.blob();
            const disposition = response.headers.get("Content-Disposition") || "";
            const fileNameMatch = disposition.match(/filename="?([^"]+)"?/i);
            const fileName = fileNameMatch ? fileNameMatch[1] : "test-cases.xlsx";

            const url = window.URL.createObjectURL(blob);
            const anchor = document.createElement("a");
            anchor.href = url;
            anchor.download = fileName;
            document.body.appendChild(anchor);
            anchor.click();
            anchor.remove();
            window.URL.revokeObjectURL(url);
        } catch (err) {
            showError("Export Error", "Failed to download Excel file.", [err.message]);
        } finally {
            exportExcelBtn.disabled = false;
            exportSpinner.classList.add("d-none");
        }
    });

    [searchFilter, typeFilter, priorityFilter].forEach((el) => {
        el.addEventListener("input", () => {
            if (currentResponse) {
                renderTestCasesTable(currentResponse.testCases);
            }
        });
    });

    function renderResults(data) {
        resultsSection.classList.remove("d-none");

        document.getElementById("resultFeatureBadge").textContent = data.featureName || "Feature";
        document.getElementById("requirementSummaryText").textContent = data.requirementSummary || "";

        renderWarnings(data.validationWarnings || []);
        renderMetrics(data.testCases || []);
        renderSimpleList("explicitRequirementsList", data.explicitRequirements || [], "No explicit requirements found.");
        renderSimpleList("assumptionsList", data.assumptions || [], "No assumptions recorded.");
        renderMissingAcceptanceCriteria(data.missingAcceptanceCriteria || []);
        renderTestCasesTable(data.testCases || []);

        resultsSection.scrollIntoView({ behavior: "smooth", block: "start" });
    }

    function renderWarnings(warnings) {
        const banner = document.getElementById("warningsBanner");
        const list = document.getElementById("warningsList");
        list.textContent = "";
        if (!warnings.length) {
            banner.classList.add("d-none");
            return;
        }
        warnings.forEach((warning) => {
            const li = document.createElement("li");
            li.textContent = warning;
            list.appendChild(li);
        });
        banner.classList.remove("d-none");
    }

    function renderMetrics(testCases) {
        const counts = {
            POSITIVE: 0,
            NEGATIVE: 0,
            BOUNDARY_VALUE: 0,
            FUNCTIONAL: 0,
            SECURITY: 0
        };
        testCases.forEach((tc) => {
            if (counts[tc.testType] !== undefined) {
                counts[tc.testType]++;
            }
        });
        document.getElementById("metricTotal").textContent = String(testCases.length);
        document.getElementById("metricPositive").textContent = String(counts.POSITIVE);
        document.getElementById("metricNegative").textContent = String(counts.NEGATIVE);
        document.getElementById("metricBoundary").textContent = String(counts.BOUNDARY_VALUE);
        document.getElementById("metricFunctional").textContent = String(counts.FUNCTIONAL);
        document.getElementById("metricSecurity").textContent = String(counts.SECURITY);
    }

    function renderSimpleList(elementId, items, emptyMessage) {
        const ul = document.getElementById(elementId);
        ul.textContent = "";
        if (!items.length) {
            const li = document.createElement("li");
            li.className = "list-group-item text-muted fst-italic";
            li.textContent = emptyMessage;
            ul.appendChild(li);
            return;
        }
        items.forEach((item) => {
            const li = document.createElement("li");
            li.className = "list-group-item";
            li.textContent = item;
            ul.appendChild(li);
        });
    }

    function renderMissingAcceptanceCriteria(gaps) {
        const tbody = document.getElementById("missingAcTableBody");
        const countBadge = document.getElementById("missingAcCount");
        tbody.textContent = "";
        countBadge.textContent = `${gaps.length} ${gaps.length === 1 ? "Gap" : "Gaps"}`;

        if (!gaps.length) {
            const tr = document.createElement("tr");
            const td = document.createElement("td");
            td.colSpan = 4;
            td.className = "text-center text-muted py-3 fst-italic";
            td.textContent = "No missing acceptance criteria reported.";
            tr.appendChild(td);
            tbody.appendChild(tr);
            return;
        }

        gaps.forEach((gap) => {
            const tr = document.createElement("tr");
            appendTextCell(tr, gap.gapId, "fw-semibold text-nowrap");
            appendTextCell(tr, gap.missingCriterion);
            appendTextCell(tr, gap.riskImpact);
            appendTextCell(tr, gap.clarifyingQuestion);
            tbody.appendChild(tr);
        });
    }

    function renderTestCasesTable(testCases) {
        const tbody = document.getElementById("testCasesTableBody");
        tbody.textContent = "";

        const query = searchFilter.value.trim().toLowerCase();
        const selectedType = typeFilter.value;
        const selectedPriority = priorityFilter.value;

        const filtered = testCases.filter((tc) => {
            if (selectedType !== "ALL" && tc.testType !== selectedType) return false;
            if (selectedPriority !== "ALL" && tc.priority !== selectedPriority) return false;
            if (!query) return true;
            const haystack = [
                tc.testCaseId,
                tc.testScenario,
                tc.preconditions,
                (tc.testSteps || []).join(" "),
                tc.testData,
                tc.expectedResult
            ].join(" ").toLowerCase();
            return haystack.includes(query);
        });

        if (!filtered.length) {
            const tr = document.createElement("tr");
            const td = document.createElement("td");
            td.colSpan = 8;
            td.className = "text-center text-muted py-4";
            td.textContent = "No test cases match the active filters.";
            tr.appendChild(td);
            tbody.appendChild(tr);
            return;
        }

        filtered.forEach((tc) => {
            const tr = document.createElement("tr");
            appendTextCell(tr, tc.testCaseId, "fw-semibold text-nowrap");
            appendTextCell(tr, tc.testScenario);
            appendTextCell(tr, tc.preconditions);

            // Render test steps as a clean ordered list using safe textContent
            const stepsTd = document.createElement("td");
            const ol = document.createElement("ol");
            ol.className = "steps-list";
            (tc.testSteps || []).forEach((step) => {
                const li = document.createElement("li");
                li.textContent = step.replace(/^\d+[.)]\s+/, "");
                ol.appendChild(li);
            });
            stepsTd.appendChild(ol);
            tr.appendChild(stepsTd);

            appendTextCell(tr, tc.testData);
            appendTextCell(tr, tc.expectedResult);

            const priorityTd = document.createElement("td");
            const priorityBadge = document.createElement("span");
            priorityBadge.className = `badge badge-priority-${tc.priority}`;
            priorityBadge.textContent = PRIORITY_LABELS[tc.priority] || tc.priority;
            priorityTd.appendChild(priorityBadge);
            tr.appendChild(priorityTd);

            const typeTd = document.createElement("td");
            const typeBadge = document.createElement("span");
            typeBadge.className = `badge badge-type-${tc.testType}`;
            typeBadge.textContent = TYPE_LABELS[tc.testType] || tc.testType;
            typeTd.appendChild(typeBadge);
            tr.appendChild(typeTd);

            tbody.appendChild(tr);
        });
    }

    function appendTextCell(row, text, className = "") {
        const td = document.createElement("td");
        if (className) td.className = className;
        td.textContent = text || "";
        row.appendChild(td);
    }

    function setLoadingState(loading, message = "") {
        generateBtn.disabled = loading;
        generateSpinner.classList.toggle("d-none", !loading);
        generateBtnText.textContent = loading ? "Generating..." : "Generate Test Cases";
        if (message) {
            statusText.textContent = message;
        }
    }

    function showError(title, message, details) {
        errorTitle.textContent = title;
        errorMessage.textContent = message;
        errorDetails.textContent = "";
        (details || []).forEach((item) => {
            const li = document.createElement("li");
            li.textContent = item;
            errorDetails.appendChild(li);
        });
        errorAlert.classList.remove("d-none");
        errorAlert.scrollIntoView({ behavior: "smooth", block: "center" });
    }

    function hideError() {
        errorAlert.classList.add("d-none");
    }

    async function safeParseJson(response) {
        try {
            return await response.json();
        } catch {
            return null;
        }
    }
})();
