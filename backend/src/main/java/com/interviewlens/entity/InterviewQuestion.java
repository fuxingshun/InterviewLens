package com.interviewlens.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.Instant;

@TableName("interview_questions")
public class InterviewQuestion {

    @TableId(type = IdType.INPUT)
    private String id;
    private String taskId;
    private String title;
    private String questionText;
    private String questionType;
    private String difficulty;
    private String sourceBasis;
    private String competencyPointsJson;
    private String followUpDirectionsJson;
    private String priority;
    private String status;
    private Integer sourceOrder;
    private Instant createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getQuestionText() { return questionText; }
    public void setQuestionText(String questionText) { this.questionText = questionText; }
    public String getQuestionType() { return questionType; }
    public void setQuestionType(String questionType) { this.questionType = questionType; }
    public String getDifficulty() { return difficulty; }
    public void setDifficulty(String difficulty) { this.difficulty = difficulty; }
    public String getSourceBasis() { return sourceBasis; }
    public void setSourceBasis(String sourceBasis) { this.sourceBasis = sourceBasis; }
    public String getCompetencyPointsJson() { return competencyPointsJson; }
    public void setCompetencyPointsJson(String competencyPointsJson) { this.competencyPointsJson = competencyPointsJson; }
    public String getFollowUpDirectionsJson() { return followUpDirectionsJson; }
    public void setFollowUpDirectionsJson(String followUpDirectionsJson) { this.followUpDirectionsJson = followUpDirectionsJson; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getSourceOrder() { return sourceOrder; }
    public void setSourceOrder(Integer sourceOrder) { this.sourceOrder = sourceOrder; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
