package com.interviewlens.dto.response;

public record QuestionBankItemResponse(
        QuestionSummaryResponse question,
        ReferenceAnswerResponse answer
) {
}
