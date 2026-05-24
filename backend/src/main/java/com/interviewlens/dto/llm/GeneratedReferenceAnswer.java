package com.interviewlens.dto.llm;

public record GeneratedReferenceAnswer(
        String answerType,
        String directAnswer,
        String detailAnswer,
        String projectRelation,
        String caveats
) {
}
