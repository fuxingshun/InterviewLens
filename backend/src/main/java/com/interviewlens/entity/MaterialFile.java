package com.interviewlens.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.interviewlens.enums.FileType;
import com.interviewlens.enums.ParseStatus;
import java.time.Instant;

@TableName("material_files")
public class MaterialFile {

    @TableId(type = IdType.INPUT)
    private String id;
    private String taskId;
    private FileType fileType;
    private String originalName;
    private String storagePath;
    private String contentType;
    private long fileSize;
    private String checksum;
    private ParseStatus parseStatus;
    private Instant createdAt;

    public MaterialFile() {
    }

    public MaterialFile(
            String id,
            String taskId,
            FileType fileType,
            String originalName,
            String storagePath,
            String contentType,
            long fileSize,
            String checksum
    ) {
        this.id = id;
        this.taskId = taskId;
        this.fileType = fileType;
        this.originalName = originalName;
        this.storagePath = storagePath;
        this.contentType = contentType;
        this.fileSize = fileSize;
        this.checksum = checksum;
        this.parseStatus = ParseStatus.PENDING;
        this.createdAt = Instant.now();
    }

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

    public FileType getFileType() {
        return fileType;
    }

    public void setFileType(FileType fileType) {
        this.fileType = fileType;
    }

    public String getOriginalName() {
        return originalName;
    }

    public void setOriginalName(String originalName) {
        this.originalName = originalName;
    }

    public String getStoragePath() {
        return storagePath;
    }

    public void setStoragePath(String storagePath) {
        this.storagePath = storagePath;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public long getFileSize() {
        return fileSize;
    }

    public void setFileSize(long fileSize) {
        this.fileSize = fileSize;
    }

    public String getChecksum() {
        return checksum;
    }

    public void setChecksum(String checksum) {
        this.checksum = checksum;
    }

    public ParseStatus getParseStatus() {
        return parseStatus;
    }

    public void setParseStatus(ParseStatus parseStatus) {
        this.parseStatus = parseStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
