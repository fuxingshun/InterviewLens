package com.interviewlens.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;

public record GenerateAnswerDraftRequest(
        @NotBlank(message = "Question is required")
        String question,

        @Valid
        List<ConversationMessageRequest> messages
) {
}
