package com.interviewlens.dto.response;

public record QuestionDetailResponse(
        QuestionSummaryResponse question,
        ReferenceAnswerResponse answer
) {
}
