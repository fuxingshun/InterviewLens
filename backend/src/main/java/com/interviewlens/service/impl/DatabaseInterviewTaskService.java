package com.interviewlens.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.interviewlens.common.error.BusinessException;
import com.interviewlens.dto.request.CreateTaskRequest;
import com.interviewlens.entity.InterviewTask;
import com.interviewlens.enums.TaskStatus;
import com.interviewlens.mapper.InterviewTaskMapper;
import com.interviewlens.service.InterviewTaskService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DatabaseInterviewTaskService implements InterviewTaskService {

    private final InterviewTaskMapper interviewTaskMapper;

    public DatabaseInterviewTaskService(InterviewTaskMapper interviewTaskMapper) {
        this.interviewTaskMapper = interviewTaskMapper;
    }

    @Override
    @Transactional
    public InterviewTask createTask(CreateTaskRequest request) {
        Instant now = Instant.now();
        InterviewTask task = new InterviewTask();
        task.setId(UUID.randomUUID().toString());
        task.setTaskName(request.taskName().trim());
        task.setTargetRole(request.targetRole());
        task.setStatus(TaskStatus.CREATED);
        task.setProgress(0);
        task.setCreatedAt(now);
        task.setUpdatedAt(now);
        interviewTaskMapper.insert(task);
        return task;
    }

    @Override
    public InterviewTask getTask(String taskId) {
        InterviewTask task = interviewTaskMapper.selectById(taskId);
        if (task == null) {
            throw BusinessException.notFound("Task not found");
        }
        return task;
    }

    @Override
    public List<InterviewTask> listRecentTasks(int limit) {
        int normalizedLimit = Math.max(1, Math.min(limit, 50));
        return interviewTaskMapper.selectList(new LambdaQueryWrapper<InterviewTask>()
                .orderByDesc(InterviewTask::getUpdatedAt)
                .orderByDesc(InterviewTask::getCreatedAt)
                .last("limit " + normalizedLimit));
    }

    @Override
    @Transactional
    public void markUploaded(String taskId) {
        updateStatus(taskId, TaskStatus.UPLOADED, 10, null);
    }

    @Override
    @Transactional
    public void markParsing(String taskId) {
        updateStatus(taskId, TaskStatus.PARSING, 30, null);
    }

    @Override
    @Transactional
    public void markReady(String taskId) {
        updateStatus(taskId, TaskStatus.READY, 100, null);
    }

    @Override
    @Transactional
    public void markFailed(String taskId) {
        updateStatus(taskId, TaskStatus.FAILED, null, null);
    }

    @Override
    @Transactional
    public void updateStatus(String taskId, TaskStatus status, Integer progress, String errorMessage) {
        InterviewTask task = getTask(taskId);
        task.setStatus(status);
        if (progress != null) {
            task.setProgress(progress);
        }
        task.setErrorMessage(errorMessage);
        task.setUpdatedAt(Instant.now());
        interviewTaskMapper.updateById(task);
    }
}
