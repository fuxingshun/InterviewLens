package com.interviewlens.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.Instant;

@TableName("resume_profiles")
public class ResumeProfile {

    @TableId(type = IdType.INPUT)
    private String id;
    private String taskId;
    private String materialFileId;
    private String rawText;
    private String structuredJson;
    private String correctedJson;
    private String techKeywords;
    private String projectKeywords;
    private Instant createdAt;
    private Instant updatedAt;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public String getMaterialFileId() {
        return materialFileId;
    }

    public void setMaterialFileId(String materialFileId) {
        this.materialFileId = materialFileId;
    }

    public String getRawText() {
        return rawText;
    }

    public void setRawText(String rawText) {
        this.rawText = rawText;
    }

    public String getStructuredJson() {
        return structuredJson;
    }

    public void setStructuredJson(String structuredJson) {
        this.structuredJson = structuredJson;
    }

    public String getCorrectedJson() {
        return correctedJson;
    }

    public void setCorrectedJson(String correctedJson) {
        this.correctedJson = correctedJson;
    }

    public String getTechKeywords() {
        return techKeywords;
    }

    public void setTechKeywords(String techKeywords) {
        this.techKeywords = techKeywords;
    }

    public String getProjectKeywords() {
        return projectKeywords;
    }

    public void setProjectKeywords(String projectKeywords) {
        this.projectKeywords = projectKeywords;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
