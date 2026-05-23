package com.interviewlens.service.impl;

import com.interviewlens.common.error.BusinessException;
import com.interviewlens.dto.response.ResumeParseResponse;
import com.interviewlens.dto.response.SourcePackageParseResponse;
import com.interviewlens.dto.response.TaskParseResultResponse;
import com.interviewlens.entity.MaterialFile;
import com.interviewlens.enums.FileType;
import com.interviewlens.parser.DocumentTextExtractor;
import com.interviewlens.parser.SourcePackageScanner;
import com.interviewlens.service.FileStorageService;
import com.interviewlens.service.InterviewTaskService;
import com.interviewlens.service.MaterialParseService;
import com.interviewlens.service.MaterialService;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

@Service
public class MaterialParseServiceImpl implements MaterialParseService {

    private final InterviewTaskService interviewTaskService;
    private final MaterialService materialService;
    private final FileStorageService fileStorageService;
    private final DocumentTextExtractor documentTextExtractor;
    private final SourcePackageScanner sourcePackageScanner;
    private final Map<String, TaskParseResultResponse> parseResults = new ConcurrentHashMap<>();

    public MaterialParseServiceImpl(
            InterviewTaskService interviewTaskService,
            MaterialService materialService,
            FileStorageService fileStorageService,
            DocumentTextExtractor documentTextExtractor,
            SourcePackageScanner sourcePackageScanner
    ) {
        this.interviewTaskService = interviewTaskService;
        this.materialService = materialService;
        this.fileStorageService = fileStorageService;
        this.documentTextExtractor = documentTextExtractor;
        this.sourcePackageScanner = sourcePackageScanner;
    }

    @Override
    public TaskParseResultResponse parseTask(String taskId) throws IOException {
        interviewTaskService.getTask(taskId);
        List<MaterialFile> materials = materialService.listMaterials(taskId);
        MaterialFile resume = materials.stream()
                .filter(material -> material.getFileType() == FileType.RESUME)
                .findFirst()
                .orElseThrow(() -> BusinessException.badRequest("Resume material is required before parsing"));

        try {
            interviewTaskService.markParsing(taskId);
            ResumeParseResponse resumeResult = parseResume(resume);
            List<SourcePackageParseResponse> sourceResults = new ArrayList<>();
            for (MaterialFile material : materials) {
                if (material.getFileType() == FileType.SOURCE_ZIP) {
                    sourceResults.add(sourcePackageScanner.scan(material, fileStorageService.resolve(material.getStoragePath())));
                }
            }

            TaskParseResultResponse result = new TaskParseResultResponse(
                    taskId,
                    resumeResult,
                    List.copyOf(sourceResults),
                    Instant.now()
            );
            parseResults.put(taskId, result);
            interviewTaskService.markReady(taskId);
            return result;
        } catch (BusinessException exception) {
            interviewTaskService.markFailed(taskId);
            throw exception;
        } catch (IOException exception) {
            interviewTaskService.markFailed(taskId);
            throw exception;
        }
    }

    @Override
    public TaskParseResultResponse getParseResult(String taskId) {
        interviewTaskService.getTask(taskId);
        TaskParseResultResponse result = parseResults.get(taskId);
        if (result == null) {
            throw BusinessException.notFound("Parse result not found");
        }
        return result;
    }

    private ResumeParseResponse parseResume(MaterialFile materialFile) throws IOException {
        String rawText = documentTextExtractor.extract(fileStorageService.resolve(materialFile.getStoragePath())).trim();
        return new ResumeParseResponse(materialFile.getId(), rawText);
    }
}
