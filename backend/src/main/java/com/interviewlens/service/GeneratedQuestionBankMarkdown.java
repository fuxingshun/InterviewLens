package com.interviewlens.service;

import java.nio.file.Path;
import java.time.Instant;

public record GeneratedQuestionBankMarkdown(
        String taskId,
        String fileName,
        Path path,
        int questionCount,
        Instant generatedAt
) {
}
