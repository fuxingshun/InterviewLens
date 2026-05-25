package com.interviewlens.dto.response;

import java.time.Instant;
import java.util.List;

public record QuestionBankGenerationEventResponse(
        String jobId,
        String taskId,
        String status,
        int progress,
        String stage,
        String message,
        List<QuestionBankGroupResponse> questionBank,
        String downloadUrl,
        String fileName,
        Instant updatedAt
) {
}
