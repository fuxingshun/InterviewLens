package com.interviewlens.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record QuestionBankMarkdownGenerateRequest(
        @Min(5)
        @Max(30)
        Integer count
) {

    public int normalizedCount() {
        return count == null ? 15 : count;
    }
}
