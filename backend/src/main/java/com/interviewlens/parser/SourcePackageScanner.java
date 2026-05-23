package com.interviewlens.parser;

import com.interviewlens.common.error.BusinessException;
import com.interviewlens.dto.response.SourcePackageParseResponse;
import com.interviewlens.entity.MaterialFile;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.springframework.stereotype.Component;

@Component
public class SourcePackageScanner {

    private static final int MAX_DIRECTORY_ENTRIES = 200;
    private static final Set<String> SKIPPED_DIRECTORIES = Set.of(
            "node_modules", "target", "build", "dist", ".git", ".idea", ".vscode"
    );
    private static final Set<String> SENSITIVE_EXACT_NAMES = Set.of(".env");

    public SourcePackageParseResponse scan(MaterialFile materialFile, Path zipPath) throws IOException {
        Path virtualRoot = Path.of("source-root").toAbsolutePath().normalize();
        int included = 0;
        int skipped = 0;
        List<String> directoryEntries = new ArrayList<>();
        List<String> riskItems = new ArrayList<>();

        try (ZipInputStream zipInput = new ZipInputStream(java.nio.file.Files.newInputStream(zipPath))) {
            ZipEntry entry;
            while ((entry = zipInput.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    continue;
                }

                String entryName = entry.getName().replace('\\', '/');
                Path normalized = virtualRoot.resolve(entryName).normalize();
                if (!normalized.startsWith(virtualRoot)) {
                    throw BusinessException.badRequest("Unsafe zip entry: " + entryName);
                }

                if (shouldSkip(entryName)) {
                    skipped++;
                    if (isSensitive(entryName)) {
                        riskItems.add("Sensitive file skipped: " + entryName);
                    }
                    continue;
                }

                included++;
                if (directoryEntries.size() < MAX_DIRECTORY_ENTRIES) {
                    directoryEntries.add(entryName);
                }
            }
        }

        return new SourcePackageParseResponse(
                materialFile.getId(),
                projectName(materialFile.getOriginalName()),
                included,
                skipped,
                List.copyOf(directoryEntries),
                List.copyOf(riskItems)
        );
    }

    private static boolean shouldSkip(String entryName) {
        return hasSkippedDirectory(entryName) || isSensitive(entryName);
    }

    private static boolean hasSkippedDirectory(String entryName) {
        for (String part : entryName.split("/")) {
            if (SKIPPED_DIRECTORIES.contains(part)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isSensitive(String entryName) {
        String filename = entryName.substring(entryName.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
        return SENSITIVE_EXACT_NAMES.contains(filename)
                || filename.contains("token")
                || filename.contains("password")
                || filename.endsWith(".key")
                || filename.endsWith(".pem")
                || filename.endsWith(".crt");
    }

    private static String projectName(String originalName) {
        if (originalName == null || originalName.isBlank()) {
            return "source";
        }
        int dotIndex = originalName.lastIndexOf('.');
        return dotIndex > 0 ? originalName.substring(0, dotIndex) : originalName;
    }
}
