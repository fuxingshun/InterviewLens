package com.interviewlens.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interviewlens.common.error.BusinessException;
import com.interviewlens.dto.response.JdParseResponse;
import com.interviewlens.dto.response.ResumeParseResponse;
import com.interviewlens.dto.response.SourcePackageParseResponse;
import com.interviewlens.entity.JdProfile;
import com.interviewlens.entity.MaterialFile;
import com.interviewlens.entity.ResumeProfile;
import com.interviewlens.entity.SourcePackage;
import com.interviewlens.enums.FileType;
import com.interviewlens.enums.ParseStatus;
import com.interviewlens.enums.TaskStatus;
import com.interviewlens.mapper.JdProfileMapper;
import com.interviewlens.mapper.MaterialFileMapper;
import com.interviewlens.mapper.ResumeProfileMapper;
import com.interviewlens.mapper.SourcePackageMapper;
import com.interviewlens.parser.DocumentTextExtractor;
import com.interviewlens.parser.ResumeOutlineExtractor;
import com.interviewlens.parser.SourcePackageScanner;
import com.interviewlens.service.FileStorageService;
import com.interviewlens.service.MaterialService;
import com.interviewlens.service.TaskProgressService;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class MaterialParseWorker {

    private final MaterialService materialService;
    private final FileStorageService fileStorageService;
    private final DocumentTextExtractor documentTextExtractor;
    private final ResumeOutlineExtractor resumeOutlineExtractor;
    private final SourcePackageScanner sourcePackageScanner;
    private final TaskProgressService taskProgressService;
    private final ResumeProfileMapper resumeProfileMapper;
    private final JdProfileMapper jdProfileMapper;
    private final SourcePackageMapper sourcePackageMapper;
    private final MaterialFileMapper materialFileMapper;
    private final ObjectMapper objectMapper;

    public MaterialParseWorker(
            MaterialService materialService,
            FileStorageService fileStorageService,
            DocumentTextExtractor documentTextExtractor,
            ResumeOutlineExtractor resumeOutlineExtractor,
            SourcePackageScanner sourcePackageScanner,
            TaskProgressService taskProgressService,
            ResumeProfileMapper resumeProfileMapper,
            JdProfileMapper jdProfileMapper,
            SourcePackageMapper sourcePackageMapper,
            MaterialFileMapper materialFileMapper,
            ObjectMapper objectMapper
    ) {
        this.materialService = materialService;
        this.fileStorageService = fileStorageService;
        this.documentTextExtractor = documentTextExtractor;
        this.resumeOutlineExtractor = resumeOutlineExtractor;
        this.sourcePackageScanner = sourcePackageScanner;
        this.taskProgressService = taskProgressService;
        this.resumeProfileMapper = resumeProfileMapper;
        this.jdProfileMapper = jdProfileMapper;
        this.sourcePackageMapper = sourcePackageMapper;
        this.materialFileMapper = materialFileMapper;
        this.objectMapper = objectMapper;
    }

    public void parse(String taskId) {
        List<MaterialFile> materials = List.of();
        try {
            materials = materialService.listMaterials(taskId);
            MaterialFile resume = materials.stream()
                    .filter(material -> material.getFileType() == FileType.RESUME)
                    .findFirst()
                    .orElseThrow(() -> BusinessException.badRequest("Resume material is required before parsing"));

            taskProgressService.updateProgress(taskId, TaskStatus.PARSING, 20, "STARTED", "开始解析材料", null);
            deleteExistingParseResult(taskId);
            updateParseStatus(materials, ParseStatus.PARSING);

            ResumeParseResponse resumeResult = parseResume(resume);
            saveResumeProfile(taskId, resumeResult);
            taskProgressService.updateProgress(taskId, TaskStatus.PARSING, 45, "RESUME_PARSED", "简历文本解析完成", null);

            List<SourcePackageParseResponse> sourceResults = parseSourcePackages(taskId, materials);
            if (!sourceResults.isEmpty()) {
                taskProgressService.updateProgress(taskId, TaskStatus.PARSING, 70, "SOURCE_PARSED", "源码包摘要完成", null);
            }

            JdParseResponse jdResult = parseJd(taskId, materials);
            if (jdResult != null) {
                taskProgressService.updateProgress(taskId, TaskStatus.PARSING, 85, "JD_PARSED", "JD 解析完成", null);
            }

            updateParseStatus(materials, ParseStatus.COMPLETED);
            taskProgressService.updateProgress(taskId, TaskStatus.READY, 100, "READY", "材料解析完成", null);
        } catch (BusinessException exception) {
            handleFailure(taskId, materials, exception.getMessage());
        } catch (IOException exception) {
            handleFailure(taskId, materials, "材料解析失败，请检查文件内容");
        } catch (RuntimeException exception) {
            handleFailure(taskId, materials, "材料解析失败，请稍后重试");
        }
    }

    private List<SourcePackageParseResponse> parseSourcePackages(String taskId, List<MaterialFile> materials) throws IOException {
        List<SourcePackageParseResponse> sourceResults = new ArrayList<>();
        for (MaterialFile material : materials) {
            if (material.getFileType() == FileType.SOURCE_ZIP) {
                SourcePackageParseResponse sourceResult =
                        sourcePackageScanner.scan(material, fileStorageService.resolve(material.getStoragePath()));
                sourceResults.add(sourceResult);
                saveSourcePackage(taskId, sourceResult);
            }
        }
        return sourceResults;
    }

    private JdParseResponse parseJd(String taskId, List<MaterialFile> materials) throws IOException {
        MaterialFile jdMaterial = materials.stream()
                .filter(material -> material.getFileType() == FileType.JD)
                .findFirst()
                .orElse(null);
        if (jdMaterial == null) {
            return null;
        }
        String rawText = documentTextExtractor.extract(fileStorageService.resolve(jdMaterial.getStoragePath())).trim();
        String summary = summarizeJd(rawText);
        JdParseResponse response = new JdParseResponse(jdMaterial.getId(), rawText, summary);
        saveJdProfile(taskId, response);
        return response;
    }

    private ResumeParseResponse parseResume(MaterialFile materialFile) throws IOException {
        String rawText = documentTextExtractor.extract(fileStorageService.resolve(materialFile.getStoragePath())).trim();
        return new ResumeParseResponse(materialFile.getId(), rawText);
    }

    private void deleteExistingParseResult(String taskId) {
        resumeProfileMapper.delete(new LambdaQueryWrapper<ResumeProfile>().eq(ResumeProfile::getTaskId, taskId));
        jdProfileMapper.delete(new LambdaQueryWrapper<JdProfile>().eq(JdProfile::getTaskId, taskId));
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

    private void saveJdProfile(String taskId, JdParseResponse jdResult) {
        JdProfile jdProfile = new JdProfile();
        jdProfile.setId(UUID.randomUUID().toString());
        jdProfile.setTaskId(taskId);
        jdProfile.setMaterialFileId(jdResult.materialFileId());
        jdProfile.setRawText(jdResult.rawText());
        jdProfile.setStructuredJson(writeJson(new JdStructuredSummary(jdResult.summary())));
        jdProfile.setMatchSummary(jdResult.summary());
        jdProfile.setMatchScore(null);
        jdProfile.setGapItemsJson("[]");
        jdProfile.setCreatedAt(Instant.now());
        jdProfileMapper.insert(jdProfile);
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

    private void updateParseStatus(List<MaterialFile> materials, ParseStatus parseStatus) {
        for (MaterialFile material : materials) {
            material.setParseStatus(parseStatus);
            materialFileMapper.updateById(material);
        }
    }

    private void handleFailure(String taskId, List<MaterialFile> materials, String message) {
        updateParseStatus(materials, ParseStatus.FAILED);
        taskProgressService.updateProgress(taskId, TaskStatus.FAILED, 0, "FAILED", message, message);
    }

    private static String summarizeJd(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return "";
        }
        String normalized = rawText.replaceAll("\\s+", " ").trim();
        if (normalized.length() <= 240) {
            return normalized;
        }
        return normalized.substring(0, 240) + "...";
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw BusinessException.badRequest("Could not serialize parse result");
        }
    }

    private record JdStructuredSummary(String summary) {
    }
}
