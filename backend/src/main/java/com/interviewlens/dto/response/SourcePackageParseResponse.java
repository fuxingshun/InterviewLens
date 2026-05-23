package com.interviewlens.dto.response;

import java.util.List;

public record SourcePackageParseResponse(
        String materialFileId,
        String projectName,
        int includedFileCount,
        int skippedFileCount,
        List<String> directoryEntries,
        List<String> riskItems
) {
}
