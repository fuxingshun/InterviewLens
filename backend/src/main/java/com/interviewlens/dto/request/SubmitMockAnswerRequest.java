package com.interviewlens.dto.request;

import jakarta.validation.constraints.NotBlank;

public record SubmitMockAnswerRequest(
        @NotBlank(message = "Answer is required")
        String answer
) {
}
