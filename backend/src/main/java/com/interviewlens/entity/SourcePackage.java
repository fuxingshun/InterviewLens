package com.interviewlens.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.Instant;

@TableName("source_packages")
public class SourcePackage {

    @TableId(type = IdType.INPUT)
    private String id;
    private String taskId;
    private String materialFileId;
    private String projectName;
    private int includedFileCount;
    private int skippedFileCount;
    private String techStackJson;
    private String directorySummaryJson;
    private String moduleSummaryJson;
    private String riskSummaryJson;
    private Instant createdAt;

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

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
    }

    public int getIncludedFileCount() {
        return includedFileCount;
    }

    public void setIncludedFileCount(int includedFileCount) {
        this.includedFileCount = includedFileCount;
    }

    public int getSkippedFileCount() {
        return skippedFileCount;
    }

    public void setSkippedFileCount(int skippedFileCount) {
        this.skippedFileCount = skippedFileCount;
    }

    public String getTechStackJson() {
        return techStackJson;
    }

    public void setTechStackJson(String techStackJson) {
        this.techStackJson = techStackJson;
    }

    public String getDirectorySummaryJson() {
        return directorySummaryJson;
    }

    public void setDirectorySummaryJson(String directorySummaryJson) {
        this.directorySummaryJson = directorySummaryJson;
    }

    public String getModuleSummaryJson() {
        return moduleSummaryJson;
    }

    public void setModuleSummaryJson(String moduleSummaryJson) {
        this.moduleSummaryJson = moduleSummaryJson;
    }

    public String getRiskSummaryJson() {
        return riskSummaryJson;
    }

    public void setRiskSummaryJson(String riskSummaryJson) {
        this.riskSummaryJson = riskSummaryJson;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
