package com.interviewlens.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interviewlens.common.error.BusinessException;
import com.interviewlens.dto.response.TaskProgressResponse;
import com.interviewlens.entity.InterviewTask;
import com.interviewlens.enums.TaskStatus;
import com.interviewlens.service.InterviewTaskService;
import com.interviewlens.service.TaskProgressService;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class RedisTaskProgressService implements TaskProgressService {

    private static final Duration PROGRESS_TTL = Duration.ofHours(24);
    private static final String KEY_PREFIX = "interviewlens:task-progress:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final InterviewTaskService interviewTaskService;
    private final Map<String, TaskProgressResponse> fallbackProgress = new ConcurrentHashMap<>();

    public RedisTaskProgressService(
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper,
            InterviewTaskService interviewTaskService
    ) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.interviewTaskService = interviewTaskService;
    }

    @Override
    public TaskProgressResponse updateProgress(
            String taskId,
            TaskStatus status,
            int progress,
            String stage,
            String message,
            String errorMessage
    ) {
        TaskProgressResponse response = new TaskProgressResponse(
                taskId,
                status,
                progress,
                stage,
                message,
                errorMessage,
                Instant.now()
        );
        writeProgress(response);
        interviewTaskService.updateStatus(taskId, status, progress, errorMessage);
        return response;
    }

    @Override
    public TaskProgressResponse getProgress(String taskId) {
        try {
            String json = redisTemplate.opsForValue().get(redisKey(taskId));
            if (json != null && !json.isBlank()) {
                return objectMapper.readValue(json, TaskProgressResponse.class);
            }
        } catch (RuntimeException | JsonProcessingException ignored) {
            TaskProgressResponse fallback = fallbackProgress.get(taskId);
            if (fallback != null) {
                return fallback;
            }
        }

        TaskProgressResponse fallback = fallbackProgress.get(taskId);
        if (fallback != null) {
            return fallback;
        }

        InterviewTask task = interviewTaskService.getTask(taskId);
        return TaskProgressResponse.fromTask(task);
    }

    private void writeProgress(TaskProgressResponse response) {
        fallbackProgress.put(response.taskId(), response);
        try {
            String json = objectMapper.writeValueAsString(response);
            redisTemplate.opsForValue().set(redisKey(response.taskId()), json, PROGRESS_TTL);
        } catch (RuntimeException | JsonProcessingException exception) {
            if (exception instanceof JsonProcessingException) {
                throw BusinessException.badRequest("Could not serialize task progress");
            }
        }
    }

    private static String redisKey(String taskId) {
        return KEY_PREFIX + taskId;
    }
}
