package com.interviewlens.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record QuestionGenerateRequest(
        @Min(1)
        @Max(5)
        Integer count
) {

    public int normalizedCount() {
        return count == null ? 3 : count;
    }
}
