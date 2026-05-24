package com.interviewlens.dto.llm;

import java.util.List;

public record GeneratedSessionScore(
        Integer overallScore,
        List<GeneratedScoreDimension> dimensionScores,
        List<GeneratedAnswerScore> answerScores,
        List<GeneratedHighRiskQuestion> highRiskQuestions
) {
}
