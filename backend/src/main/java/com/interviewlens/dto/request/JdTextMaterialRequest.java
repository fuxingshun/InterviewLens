package com.interviewlens.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record JdTextMaterialRequest(
        @NotBlank(message = "JD text is required")
        @Size(max = 200_000, message = "JD text is too long")
        String jdText
) {
}
