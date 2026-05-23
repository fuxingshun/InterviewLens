package com.interviewlens.dto.response;

import com.interviewlens.entity.MaterialFile;
import com.interviewlens.enums.FileType;
import com.interviewlens.enums.ParseStatus;
import java.time.Instant;

public record MaterialFileResponse(
        String id,
        String taskId,
        FileType fileType,
        String originalName,
        String contentType,
        long fileSize,
        String checksum,
        ParseStatus parseStatus,
        Instant createdAt
) {

    public static MaterialFileResponse from(MaterialFile materialFile) {
        return new MaterialFileResponse(
                materialFile.getId(),
                materialFile.getTaskId(),
                materialFile.getFileType(),
                materialFile.getOriginalName(),
                materialFile.getContentType(),
                materialFile.getFileSize(),
                materialFile.getChecksum(),
                materialFile.getParseStatus(),
                materialFile.getCreatedAt()
        );
    }
}
