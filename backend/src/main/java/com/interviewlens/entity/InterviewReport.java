package com.interviewlens.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.Instant;

@TableName("interview_reports")
public class InterviewReport {

    @TableId(type = IdType.INPUT)
    private String id;
    private String taskId;
    private String sessionId;
    private Integer overallScore;
    private String dimensionScoresJson;
    private String highRiskQuestionsJson;
    private String weaknessSummary;
    private String reviewPlan;
    private String reportMarkdown;
    private Instant createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }
    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }
    public Integer getOverallScore() { return overallScore; }
    public void setOverallScore(Integer overallScore) { this.overallScore = overallScore; }
    public String getDimensionScoresJson() { return dimensionScoresJson; }
    public void setDimensionScoresJson(String dimensionScoresJson) { this.dimensionScoresJson = dimensionScoresJson; }
    public String getHighRiskQuestionsJson() { return highRiskQuestionsJson; }
    public void setHighRiskQuestionsJson(String highRiskQuestionsJson) { this.highRiskQuestionsJson = highRiskQuestionsJson; }
    public String getWeaknessSummary() { return weaknessSummary; }
    public void setWeaknessSummary(String weaknessSummary) { this.weaknessSummary = weaknessSummary; }
    public String getReviewPlan() { return reviewPlan; }
    public void setReviewPlan(String reviewPlan) { this.reviewPlan = reviewPlan; }
    public String getReportMarkdown() { return reportMarkdown; }
    public void setReportMarkdown(String reportMarkdown) { this.reportMarkdown = reportMarkdown; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
