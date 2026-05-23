package com.interviewlens.entity;

import com.interviewlens.enums.FileType;
import com.interviewlens.enums.ParseStatus;
import java.time.Instant;

public class MaterialFile {

    private final String id;
    private final String taskId;
    private final FileType fileType;
    private final String originalName;
    private final String storagePath;
    private final String contentType;
    private final long fileSize;
    private final String checksum;
    private final ParseStatus parseStatus;
    private final Instant createdAt;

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

    public String getTaskId() {
        return taskId;
    }

    public FileType getFileType() {
        return fileType;
    }

    public String getOriginalName() {
        return originalName;
    }

    public String getStoragePath() {
        return storagePath;
    }

    public String getContentType() {
        return contentType;
    }

    public long getFileSize() {
        return fileSize;
    }

    public String getChecksum() {
        return checksum;
    }

    public ParseStatus getParseStatus() {
        return parseStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
