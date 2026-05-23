package com.interviewlens.dto.request;

import jakarta.validation.constraints.NotBlank;

public record ConversationMessageRequest(
        @NotBlank(message = "Message role is required")
        String role,

        @NotBlank(message = "Message content is required")
        String content
) {
}
