package com.interviewlens.dto.response;

import com.interviewlens.dto.llm.GeneratedHighRiskQuestion;

public record HighRiskQuestionResponse(
        String recordId,
        String question,
        Integer score,
        String risk
) {

    public static HighRiskQuestionResponse from(GeneratedHighRiskQuestion question) {
        if (question == null) {
            return null;
        }
        return new HighRiskQuestionResponse(
                question.recordId(),
                question.question(),
                question.score(),
                question.risk()
        );
    }
}
