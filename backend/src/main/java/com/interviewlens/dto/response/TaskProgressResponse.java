package com.interviewlens.dto.response;

import com.interviewlens.entity.InterviewTask;
import com.interviewlens.enums.TaskStatus;
import java.time.Instant;

public record TaskProgressResponse(
        String taskId,
        TaskStatus status,
        int progress,
        String stage,
        String message,
        String errorMessage,
        Instant updatedAt
) {

    public static TaskProgressResponse fromTask(InterviewTask task) {
        return new TaskProgressResponse(
                task.getId(),
                task.getStatus(),
                task.getProgress(),
                task.getStatus().name(),
                defaultMessage(task.getStatus()),
                task.getErrorMessage(),
                task.getUpdatedAt()
        );
    }

    private static String defaultMessage(TaskStatus status) {
        return switch (status) {
            case CREATED -> "任务已创建";
            case UPLOADED -> "材料已上传";
            case PARSING -> "正在解析材料";
            case READY -> "材料解析完成";
            case GENERATING -> "正在生成内容";
            case COMPLETED -> "任务已完成";
            case FAILED -> "任务处理失败";
        };
    }
}
