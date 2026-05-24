package com.interviewlens.service;

import com.interviewlens.dto.request.CreateTaskRequest;
import com.interviewlens.entity.InterviewTask;
import com.interviewlens.enums.TaskStatus;
import java.util.List;

public interface InterviewTaskService {

    InterviewTask createTask(CreateTaskRequest request);

    InterviewTask getTask(String taskId);

    List<InterviewTask> listRecentTasks(int limit);

    void markUploaded(String taskId);

    void markParsing(String taskId);

    void markReady(String taskId);

    void markFailed(String taskId);

    void updateStatus(String taskId, TaskStatus status, Integer progress, String errorMessage);
}
