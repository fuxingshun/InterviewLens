package com.interviewlens.dto.response;

import com.interviewlens.entity.InterviewTask;
import com.interviewlens.entity.InterviewReport;
import com.interviewlens.enums.TargetRole;
import com.interviewlens.enums.TaskStatus;
import java.time.Instant;
import java.util.Optional;

public record InterviewTaskResponse(
        String id,
        String taskName,
        TargetRole targetRole,
        TaskStatus status,
        int progress,
        String errorMessage,
        String latestReportId,
        String latestReportSessionId,
        Integer latestReportScore,
        Instant latestReportCreatedAt,
        Instant createdAt,
        Instant updatedAt
) {

    public static InterviewTaskResponse from(InterviewTask task) {
        return from(task, Optional.empty());
    }

    public static InterviewTaskResponse from(InterviewTask task, Optional<InterviewReport> latestReport) {
        InterviewReport report = latestReport.orElse(null);
        return new InterviewTaskResponse(
                task.getId(),
                task.getTaskName(),
                task.getTargetRole(),
                task.getStatus(),
                task.getProgress(),
                task.getErrorMessage(),
                report == null ? null : report.getId(),
                report == null ? null : report.getSessionId(),
                report == null ? null : report.getOverallScore(),
                report == null ? null : report.getCreatedAt(),
                task.getCreatedAt(),
                task.getUpdatedAt()
        );
    }
}
