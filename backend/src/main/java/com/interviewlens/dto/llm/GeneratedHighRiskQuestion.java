package com.interviewlens.dto.llm;

public record GeneratedHighRiskQuestion(
        String recordId,
        String question,
        Integer score,
        String risk
) {
}
