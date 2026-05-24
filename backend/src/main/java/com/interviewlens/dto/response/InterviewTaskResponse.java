package com.interviewlens.dto.response;

import com.interviewlens.entity.InterviewTask;
import com.interviewlens.enums.TargetRole;
import com.interviewlens.enums.TaskStatus;
import java.time.Instant;

public record InterviewTaskResponse(
        String id,
        String taskName,
        TargetRole targetRole,
        TaskStatus status,
        int progress,
        String errorMessage,
        Instant createdAt,
        Instant updatedAt
) {

    public static InterviewTaskResponse from(InterviewTask task) {
        return new InterviewTaskResponse(
                task.getId(),
                task.getTaskName(),
                task.getTargetRole(),
                task.getStatus(),
                task.getProgress(),
                task.getErrorMessage(),
                task.getCreatedAt(),
                task.getUpdatedAt()
        );
    }
}
