package com.interviewlens.service.impl;

import com.interviewlens.common.error.BusinessException;
import com.interviewlens.dto.request.CreateTaskRequest;
import com.interviewlens.entity.InterviewTask;
import com.interviewlens.enums.TaskStatus;
import com.interviewlens.service.InterviewTaskService;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryInterviewTaskService implements InterviewTaskService {

    private final Map<String, InterviewTask> tasks = new ConcurrentHashMap<>();

    @Override
    public InterviewTask createTask(CreateTaskRequest request) {
        String id = UUID.randomUUID().toString();
        InterviewTask task = new InterviewTask(id, request.taskName().trim(), request.targetRole());
        tasks.put(id, task);
        return task;
    }

    @Override
    public InterviewTask getTask(String taskId) {
        InterviewTask task = tasks.get(taskId);
        if (task == null) {
            throw BusinessException.notFound("Task not found");
        }
        return task;
    }

    @Override
    public List<InterviewTask> listRecentTasks(int limit) {
        int normalizedLimit = Math.max(1, Math.min(limit, 50));
        return tasks.values().stream()
                .sorted(Comparator.comparing(InterviewTask::getUpdatedAt).reversed())
                .limit(normalizedLimit)
                .toList();
    }

    @Override
    public void markUploaded(String taskId) {
        updateStatus(taskId, TaskStatus.UPLOADED, 10, null);
    }

    @Override
    public void markParsing(String taskId) {
        updateStatus(taskId, TaskStatus.PARSING, 30, null);
    }

    @Override
    public void markReady(String taskId) {
        updateStatus(taskId, TaskStatus.READY, 100, null);
    }

    @Override
    public void markFailed(String taskId) {
        updateStatus(taskId, TaskStatus.FAILED, null, null);
    }

    @Override
    public void updateStatus(String taskId, TaskStatus status, Integer progress, String errorMessage) {
        InterviewTask task = getTask(taskId);
        task.setStatus(status);
        if (progress != null) {
            task.setProgress(progress);
        }
        task.setErrorMessage(errorMessage);
        task.setUpdatedAt(Instant.now());
    }
}
