package com.interviewlens.service;

import com.interviewlens.dto.response.TaskProgressResponse;
import com.interviewlens.enums.TaskStatus;

public interface TaskProgressService {

    TaskProgressResponse updateProgress(
            String taskId,
            TaskStatus status,
            int progress,
            String stage,
            String message,
            String errorMessage
    );

    TaskProgressResponse getProgress(String taskId);
}
