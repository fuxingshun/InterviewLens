package com.interviewlens.service;

import com.interviewlens.dto.request.CreateTaskRequest;
import com.interviewlens.entity.InterviewTask;

public interface InterviewTaskService {

    InterviewTask createTask(CreateTaskRequest request);

    InterviewTask getTask(String taskId);

    void markUploaded(String taskId);

    void markParsing(String taskId);

    void markReady(String taskId);

    void markFailed(String taskId);
}
