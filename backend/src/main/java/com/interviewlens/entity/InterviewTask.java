package com.interviewlens.entity;

import com.interviewlens.enums.TargetRole;
import com.interviewlens.enums.TaskStatus;
import java.time.Instant;

public class InterviewTask {

    private final String id;
    private final String taskName;
    private final TargetRole targetRole;
    private TaskStatus status;
    private int progress;
    private final Instant createdAt;
    private Instant updatedAt;

    public InterviewTask(String id, String taskName, TargetRole targetRole) {
        this.id = id;
        this.taskName = taskName;
        this.targetRole = targetRole;
        this.status = TaskStatus.CREATED;
        this.progress = 0;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public String getId() {
        return id;
    }

    public String getTaskName() {
        return taskName;
    }

    public TargetRole getTargetRole() {
        return targetRole;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
        this.updatedAt = Instant.now();
    }

    public int getProgress() {
        return progress;
    }

    public void setProgress(int progress) {
        this.progress = progress;
        this.updatedAt = Instant.now();
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
