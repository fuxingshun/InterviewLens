package com.interviewlens.dto.llm;

import java.util.List;

public record GeneratedAnswerScore(
        String recordId,
        Integer scoreTotal,
        List<GeneratedScoreDimension> dimensions,
        String improvementAdvice,
        String betterAnswer
) {
}
