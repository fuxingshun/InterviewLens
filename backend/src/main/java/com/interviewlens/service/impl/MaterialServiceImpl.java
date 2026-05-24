package com.interviewlens.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.interviewlens.common.error.BusinessException;
import com.interviewlens.entity.MaterialFile;
import com.interviewlens.enums.FileType;
import com.interviewlens.mapper.MaterialFileMapper;
import com.interviewlens.service.FileStorageService;
import com.interviewlens.service.InterviewTaskService;
import com.interviewlens.service.MaterialService;
import com.interviewlens.storage.StoredFile;
import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Service
public class MaterialServiceImpl implements MaterialService {

    private static final long MAX_RESUME_SIZE = 20L * 1024 * 1024;
    private static final long MAX_SOURCE_ZIP_SIZE = 400L * 1024 * 1024;
    private static final long MAX_JD_SIZE = 20L * 1024 * 1024;
    private static final Set<String> RESUME_EXTENSIONS = Set.of("pdf", "docx", "md", "markdown", "txt");
    private static final Set<String> JD_EXTENSIONS = Set.of("pdf", "docx", "md", "markdown", "txt");

    private final InterviewTaskService interviewTaskService;
    private final FileStorageService fileStorageService;
    private final MaterialFileMapper materialFileMapper;

    public MaterialServiceImpl(
            InterviewTaskService interviewTaskService,
            FileStorageService fileStorageService,
            MaterialFileMapper materialFileMapper
    ) {
        this.interviewTaskService = interviewTaskService;
        this.fileStorageService = fileStorageService;
        this.materialFileMapper = materialFileMapper;
    }

    @Override
    @Transactional
    public MaterialFile uploadMaterial(String taskId, FileType fileType, MultipartFile file) throws IOException {
        interviewTaskService.getTask(taskId);
        validateFile(fileType, file);

        StoredFile storedFile = fileStorageService.store(taskId, file);
        MaterialFile materialFile = new MaterialFile(
                UUID.randomUUID().toString(),
                taskId,
                fileType,
                StringUtils.cleanPath(file.getOriginalFilename() == null ? "upload" : file.getOriginalFilename()),
                storedFile.storagePath(),
                file.getContentType(),
                storedFile.fileSize(),
                storedFile.checksum()
        );

        materialFileMapper.insert(materialFile);
        interviewTaskService.markUploaded(taskId);
        return materialFile;
    }

    @Override
    @Transactional
    public MaterialFile uploadJdText(String taskId, String jdText) throws IOException {
        interviewTaskService.getTask(taskId);
        String normalizedText = jdText == null ? "" : jdText.trim();
        if (normalizedText.isBlank()) {
            throw BusinessException.badRequest("JD text is required");
        }
        if (normalizedText.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_JD_SIZE) {
            throw BusinessException.badRequest("JD text must be no larger than 20MB");
        }

        StoredFile storedFile = fileStorageService.storeText(taskId, "jd-text.txt", normalizedText, "text/plain");
        MaterialFile materialFile = new MaterialFile(
                UUID.randomUUID().toString(),
                taskId,
                FileType.JD,
                "jd-text.txt",
                storedFile.storagePath(),
                "text/plain",
                storedFile.fileSize(),
                storedFile.checksum()
        );

        materialFileMapper.insert(materialFile);
        interviewTaskService.markUploaded(taskId);
        return materialFile;
    }

    @Override
    public List<MaterialFile> listMaterials(String taskId) {
        interviewTaskService.getTask(taskId);
        return materialFileMapper.selectList(new LambdaQueryWrapper<MaterialFile>()
                        .eq(MaterialFile::getTaskId, taskId))
                .stream()
                .sorted(Comparator.comparing(MaterialFile::getCreatedAt))
                .toList();
    }

    private static void validateFile(FileType fileType, MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw BusinessException.badRequest("Uploaded file is required");
        }
        String filename = StringUtils.cleanPath(file.getOriginalFilename() == null ? "" : file.getOriginalFilename());
        String extension = extensionOf(filename);

        switch (fileType) {
            case RESUME -> validateResume(file, extension);
            case SOURCE_ZIP -> validateSourceZip(file, extension);
            case JD -> validateJd(file, extension);
        }
    }

    private static void validateResume(MultipartFile file, String extension) {
        if (file.getSize() > MAX_RESUME_SIZE) {
            throw BusinessException.badRequest("Resume file must be no larger than 20MB");
        }
        if (!RESUME_EXTENSIONS.contains(extension)) {
            throw BusinessException.badRequest("Resume file must be PDF, DOCX, Markdown, or TXT");
        }
    }

    private static void validateSourceZip(MultipartFile file, String extension) {
        if (file.getSize() > MAX_SOURCE_ZIP_SIZE) {
            throw BusinessException.badRequest("Source package must be no larger than 400MB");
        }
        if (!"zip".equals(extension)) {
            throw BusinessException.badRequest("Source package must be a zip file");
        }
        validateZipHeader(file);
    }

    private static void validateJd(MultipartFile file, String extension) {
        if (file.getSize() > MAX_JD_SIZE) {
            throw BusinessException.badRequest("JD file must be no larger than 20MB");
        }
        if (!JD_EXTENSIONS.contains(extension)) {
            throw BusinessException.badRequest("JD file must be PDF, DOCX, Markdown, or TXT");
        }
    }

    private static String extensionOf(String filename) {
        int dotIndex = filename.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == filename.length() - 1) {
            return "";
        }
        return filename.substring(dotIndex + 1).toLowerCase();
    }

    private static void validateZipHeader(MultipartFile file) {
        try (var inputStream = file.getInputStream()) {
            byte[] header = inputStream.readNBytes(2);
            if (header.length < 2 || header[0] != 'P' || header[1] != 'K') {
                throw BusinessException.badRequest("Source package zip file header is invalid");
            }
        } catch (IOException exception) {
            throw BusinessException.badRequest("Could not read source package zip file header");
        }
    }
}
