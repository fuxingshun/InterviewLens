package com.interviewlens.service.impl;

import com.interviewlens.common.error.BusinessException;
import com.interviewlens.dto.request.CreateTaskRequest;
import com.interviewlens.entity.InterviewTask;
import com.interviewlens.enums.TaskStatus;
import com.interviewlens.service.InterviewTaskService;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

@Service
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
    public void markUploaded(String taskId) {
        InterviewTask task = getTask(taskId);
        task.setStatus(TaskStatus.UPLOADED);
        task.setProgress(10);
    }

    @Override
    public void markParsing(String taskId) {
        InterviewTask task = getTask(taskId);
        task.setStatus(TaskStatus.PARSING);
        task.setProgress(30);
    }

    @Override
    public void markReady(String taskId) {
        InterviewTask task = getTask(taskId);
        task.setStatus(TaskStatus.READY);
        task.setProgress(100);
    }

    @Override
    public void markFailed(String taskId) {
        InterviewTask task = getTask(taskId);
        task.setStatus(TaskStatus.FAILED);
    }
}
