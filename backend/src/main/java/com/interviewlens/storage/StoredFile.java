package com.interviewlens.storage;

public record StoredFile(
        String storagePath,
        String checksum,
        long fileSize
) {
}
