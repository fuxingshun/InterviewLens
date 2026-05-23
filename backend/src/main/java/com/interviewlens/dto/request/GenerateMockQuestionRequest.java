package com.interviewlens.dto.request;

import jakarta.validation.Valid;
import java.util.List;

public record GenerateMockQuestionRequest(
        @Valid
        List<ConversationMessageRequest> messages
) {
}
