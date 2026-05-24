package com.interviewlens.storage;

import com.interviewlens.common.error.BusinessException;
import com.interviewlens.config.StorageProperties;
import com.interviewlens.service.FileStorageService;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Service
public class LocalFileStorageClient implements FileStorageService {

    private final Path rootPath;

    public LocalFileStorageClient(StorageProperties storageProperties) {
        this.rootPath = Path.of(storageProperties.rootPath()).toAbsolutePath().normalize();
    }

    @Override
    public StoredFile store(String taskId, MultipartFile file) throws IOException {
        String originalFilename = StringUtils.cleanPath(file.getOriginalFilename() == null ? "upload" : file.getOriginalFilename());
        String extension = extensionOf(originalFilename);
        String storedFilename = UUID.randomUUID() + (extension.isBlank() ? "" : "." + extension);
        Path taskDirectory = rootPath.resolve("uploads").resolve(taskId).normalize();
        Path target = taskDirectory.resolve(storedFilename).normalize();

        if (!target.startsWith(taskDirectory)) {
            throw BusinessException.badRequest("Invalid file path");
        }

        Files.createDirectories(taskDirectory);

        MessageDigest digest = sha256();
        try (InputStream inputStream = file.getInputStream();
             DigestInputStream digestInputStream = new DigestInputStream(inputStream, digest)) {
            Files.copy(digestInputStream, target);
        }

        String checksum = HexFormat.of().formatHex(digest.digest());
        return new StoredFile(rootPath.relativize(target).toString().replace('\\', '/'), checksum, Files.size(target));
    }

    @Override
    public StoredFile storeText(String taskId, String filename, String content, String contentType) throws IOException {
        String originalFilename = StringUtils.cleanPath(filename == null ? "text.txt" : filename);
        String extension = extensionOf(originalFilename);
        String storedFilename = UUID.randomUUID() + (extension.isBlank() ? ".txt" : "." + extension);
        Path taskDirectory = rootPath.resolve("uploads").resolve(taskId).normalize();
        Path target = taskDirectory.resolve(storedFilename).normalize();

        if (!target.startsWith(taskDirectory)) {
            throw BusinessException.badRequest("Invalid file path");
        }

        Files.createDirectories(taskDirectory);
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        Files.write(target, bytes);

        MessageDigest digest = sha256();
        byte[] checksumBytes = digest.digest(bytes);
        String checksum = HexFormat.of().formatHex(checksumBytes);
        return new StoredFile(rootPath.relativize(target).toString().replace('\\', '/'), checksum, Files.size(target));
    }

    @Override
    public Path resolve(String storagePath) {
        Path resolved = rootPath.resolve(storagePath).normalize();
        if (!resolved.startsWith(rootPath)) {
            throw BusinessException.badRequest("Invalid storage path");
        }
        return resolved;
    }

    private static String extensionOf(String filename) {
        int dotIndex = filename.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == filename.length() - 1) {
            return "";
        }
        return filename.substring(dotIndex + 1).toLowerCase();
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "SHA-256 checksum is unavailable");
        }
    }
}
