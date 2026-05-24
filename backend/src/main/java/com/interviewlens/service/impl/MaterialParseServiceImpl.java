package com.interviewlens.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interviewlens.common.error.BusinessException;
import com.interviewlens.dto.response.ResumeParseResponse;
import com.interviewlens.dto.response.SourcePackageParseResponse;
import com.interviewlens.dto.response.TaskParseResultResponse;
import com.interviewlens.entity.MaterialFile;
import com.interviewlens.entity.ResumeProfile;
import com.interviewlens.entity.SourcePackage;
import com.interviewlens.enums.FileType;
import com.interviewlens.enums.ParseStatus;
import com.interviewlens.mapper.MaterialFileMapper;
import com.interviewlens.mapper.ResumeProfileMapper;
import com.interviewlens.mapper.SourcePackageMapper;
import com.interviewlens.parser.DocumentTextExtractor;
import com.interviewlens.parser.ResumeOutlineExtractor;
import com.interviewlens.parser.SourcePackageScanner;
import com.interviewlens.service.FileStorageService;
import com.interviewlens.service.InterviewTaskService;
import com.interviewlens.service.MaterialParseService;
import com.interviewlens.service.MaterialService;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MaterialParseServiceImpl implements MaterialParseService {

    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {
    };

    private final InterviewTaskService interviewTaskService;
    private final MaterialService materialService;
    private final FileStorageService fileStorageService;
    private final DocumentTextExtractor documentTextExtractor;
    private final ResumeOutlineExtractor resumeOutlineExtractor;
    private final SourcePackageScanner sourcePackageScanner;
    private final ResumeProfileMapper resumeProfileMapper;
    private final SourcePackageMapper sourcePackageMapper;
    private final MaterialFileMapper materialFileMapper;
    private final ObjectMapper objectMapper;

    public MaterialParseServiceImpl(
            InterviewTaskService interviewTaskService,
            MaterialService materialService,
            FileStorageService fileStorageService,
            DocumentTextExtractor documentTextExtractor,
            ResumeOutlineExtractor resumeOutlineExtractor,
            SourcePackageScanner sourcePackageScanner,
            ResumeProfileMapper resumeProfileMapper,
            SourcePackageMapper sourcePackageMapper,
            MaterialFileMapper materialFileMapper,
            ObjectMapper objectMapper
    ) {
        this.interviewTaskService = interviewTaskService;
        this.materialService = materialService;
        this.fileStorageService = fileStorageService;
        this.documentTextExtractor = documentTextExtractor;
        this.resumeOutlineExtractor = resumeOutlineExtractor;
        this.sourcePackageScanner = sourcePackageScanner;
        this.resumeProfileMapper = resumeProfileMapper;
        this.sourcePackageMapper = sourcePackageMapper;
        this.materialFileMapper = materialFileMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public TaskParseResultResponse parseTask(String taskId) throws IOException {
        interviewTaskService.getTask(taskId);
        List<MaterialFile> materials = materialService.listMaterials(taskId);
        MaterialFile resume = materials.stream()
                .filter(material -> material.getFileType() == FileType.RESUME)
                .findFirst()
                .orElseThrow(() -> BusinessException.badRequest("Resume material is required before parsing"));

        try {
            interviewTaskService.markParsing(taskId);
            deleteExistingParseResult(taskId);
            updateParseStatus(materials, ParseStatus.PARSING);
            ResumeParseResponse resumeResult = parseResume(resume);
            saveResumeProfile(taskId, resumeResult);
            List<SourcePackageParseResponse> sourceResults = new ArrayList<>();
            for (MaterialFile material : materials) {
                if (material.getFileType() == FileType.SOURCE_ZIP) {
                    SourcePackageParseResponse sourceResult =
                            sourcePackageScanner.scan(material, fileStorageService.resolve(material.getStoragePath()));
                    sourceResults.add(sourceResult);
                    saveSourcePackage(taskId, sourceResult);
                }
            }

            TaskParseResultResponse result = new TaskParseResultResponse(
                    taskId,
                    resumeResult,
                    List.copyOf(sourceResults),
                    Instant.now()
            );
            updateParseStatus(materials, ParseStatus.COMPLETED);
            interviewTaskService.markReady(taskId);
            return result;
        } catch (BusinessException exception) {
            updateParseStatus(materials, ParseStatus.FAILED);
            interviewTaskService.markFailed(taskId);
            throw exception;
        } catch (IOException exception) {
            updateParseStatus(materials, ParseStatus.FAILED);
            interviewTaskService.markFailed(taskId);
            throw exception;
        }
    }

    @Override
    public TaskParseResultResponse getParseResult(String taskId) {
        interviewTaskService.getTask(taskId);
        ResumeProfile resumeProfile = resumeProfileMapper.selectOne(new LambdaQueryWrapper<ResumeProfile>()
                .eq(ResumeProfile::getTaskId, taskId)
                .last("limit 1"));
        if (resumeProfile == null) {
            throw BusinessException.notFound("Parse result not found");
        }
        List<SourcePackageParseResponse> sourcePackages = sourcePackageMapper.selectList(
                        new LambdaQueryWrapper<SourcePackage>()
                                .eq(SourcePackage::getTaskId, taskId)
                                .orderByAsc(SourcePackage::getCreatedAt))
                .stream()
                .map(this::toResponse)
                .toList();

        return new TaskParseResultResponse(
                taskId,
                new ResumeParseResponse(resumeProfile.getMaterialFileId(), resumeProfile.getRawText()),
                sourcePackages,
                resumeProfile.getUpdatedAt()
        );
    }

    private ResumeParseResponse parseResume(MaterialFile materialFile) throws IOException {
        String rawText = documentTextExtractor.extract(fileStorageService.resolve(materialFile.getStoragePath())).trim();
        return new ResumeParseResponse(materialFile.getId(), rawText);
    }

    private void deleteExistingParseResult(String taskId) {
        resumeProfileMapper.delete(new LambdaQueryWrapper<ResumeProfile>().eq(ResumeProfile::getTaskId, taskId));
        sourcePackageMapper.delete(new LambdaQueryWrapper<SourcePackage>().eq(SourcePackage::getTaskId, taskId));
    }

    private void saveResumeProfile(String taskId, ResumeParseResponse resumeResult) {
        Instant now = Instant.now();
        ResumeProfile resumeProfile = new ResumeProfile();
        resumeProfile.setId(UUID.randomUUID().toString());
        resumeProfile.setTaskId(taskId);
        resumeProfile.setMaterialFileId(resumeResult.materialFileId());
        resumeProfile.setRawText(resumeResult.rawText());
        resumeProfile.setStructuredJson(writeJson(resumeOutlineExtractor.extract(resumeResult.rawText())));
        resumeProfile.setCorrectedJson("{}");
        resumeProfile.setTechKeywords("[]");
        resumeProfile.setProjectKeywords("[]");
        resumeProfile.setCreatedAt(now);
        resumeProfile.setUpdatedAt(now);
        resumeProfileMapper.insert(resumeProfile);
    }

    private void saveSourcePackage(String taskId, SourcePackageParseResponse sourceResult) {
        SourcePackage sourcePackage = new SourcePackage();
        sourcePackage.setId(UUID.randomUUID().toString());
        sourcePackage.setTaskId(taskId);
        sourcePackage.setMaterialFileId(sourceResult.materialFileId());
        sourcePackage.setProjectName(sourceResult.projectName());
        sourcePackage.setIncludedFileCount(sourceResult.includedFileCount());
        sourcePackage.setSkippedFileCount(sourceResult.skippedFileCount());
        sourcePackage.setTechStackJson("[]");
        sourcePackage.setDirectorySummaryJson(writeJson(sourceResult.directoryEntries()));
        sourcePackage.setModuleSummaryJson("[]");
        sourcePackage.setRiskSummaryJson(writeJson(sourceResult.riskItems()));
        sourcePackage.setCreatedAt(Instant.now());
        sourcePackageMapper.insert(sourcePackage);
    }

    private SourcePackageParseResponse toResponse(SourcePackage sourcePackage) {
        return new SourcePackageParseResponse(
                sourcePackage.getMaterialFileId(),
                sourcePackage.getProjectName(),
                sourcePackage.getIncludedFileCount(),
                sourcePackage.getSkippedFileCount(),
                readStringList(sourcePackage.getDirectorySummaryJson()),
                readStringList(sourcePackage.getRiskSummaryJson())
        );
    }

    private void updateParseStatus(List<MaterialFile> materials, ParseStatus parseStatus) {
        for (MaterialFile material : materials) {
            material.setParseStatus(parseStatus);
            materialFileMapper.updateById(material);
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw BusinessException.badRequest("Could not serialize parse result");
        }
    }

    private List<String> readStringList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, STRING_LIST_TYPE);
        } catch (JsonProcessingException exception) {
            throw BusinessException.badRequest("Could not read stored parse result");
        }
    }
}
