package com.aitestgen.model;

import jakarta.validation.constraints.NotBlank;

/**
 * Captures a missing or ambiguous acceptance criterion identified by the AI agent
 * while analyzing software requirements.
 */
public class MissingAcceptanceCriterion {

    @NotBlank(message = "Gap ID is required")
    private String gapId;

    @NotBlank(message = "Missing acceptance criterion description is required")
    private String missingCriterion;

    @NotBlank(message = "Risk impact is required")
    private String riskImpact;

    @NotBlank(message = "Clarifying question is required")
    private String clarifyingQuestion;

    public MissingAcceptanceCriterion() {
    }

    public MissingAcceptanceCriterion(
            String gapId,
            String missingCriterion,
            String riskImpact,
            String clarifyingQuestion) {
        this.gapId = gapId;
        this.missingCriterion = missingCriterion;
        this.riskImpact = riskImpact;
        this.clarifyingQuestion = clarifyingQuestion;
    }

    public String getGapId() {
        return gapId;
    }

    public void setGapId(String gapId) {
        this.gapId = gapId;
    }

    public String getMissingCriterion() {
        return missingCriterion;
    }

    public void setMissingCriterion(String missingCriterion) {
        this.missingCriterion = missingCriterion;
    }

    public String getRiskImpact() {
        return riskImpact;
    }

    public void setRiskImpact(String riskImpact) {
        this.riskImpact = riskImpact;
    }

    public String getClarifyingQuestion() {
        return clarifyingQuestion;
    }

    public void setClarifyingQuestion(String clarifyingQuestion) {
        this.clarifyingQuestion = clarifyingQuestion;
    }
}
