package com.interviewlens.dto.response;

import java.time.Instant;
import java.util.List;

public record TaskParseResultResponse(
        String taskId,
        ResumeParseResponse resume,
        List<SourcePackageParseResponse> sourcePackages,
        Instant parsedAt
) {
}
