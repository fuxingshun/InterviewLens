package com.interviewlens.dto.response;

public record JdParseResponse(
        String materialFileId,
        String rawText,
        String summary
) {
}
