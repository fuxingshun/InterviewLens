package com.interviewlens.dto.request;

import com.interviewlens.enums.TargetRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateTaskRequest(
        @NotBlank
        @Size(max = 100)
        String taskName,

        @NotNull
        TargetRole targetRole
) {
}
