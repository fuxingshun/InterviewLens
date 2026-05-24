package com.interviewlens.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interviewlens.common.error.BusinessException;
import com.interviewlens.dto.response.JdParseResponse;
import com.interviewlens.dto.response.ResumeParseResponse;
import com.interviewlens.dto.response.SourcePackageParseResponse;
import com.interviewlens.dto.response.TaskParseResultResponse;
import com.interviewlens.dto.response.TaskProgressResponse;
import com.interviewlens.entity.JdProfile;
import com.interviewlens.entity.ResumeProfile;
import com.interviewlens.entity.SourcePackage;
import com.interviewlens.enums.TaskStatus;
import com.interviewlens.mapper.JdProfileMapper;
import com.interviewlens.mapper.ResumeProfileMapper;
import com.interviewlens.mapper.SourcePackageMapper;
import com.interviewlens.service.InterviewTaskService;
import com.interviewlens.service.MaterialParseService;
import com.interviewlens.service.TaskProgressService;
import java.util.List;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;

@Service
public class MaterialParseServiceImpl implements MaterialParseService {

    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {
    };

    private final InterviewTaskService interviewTaskService;
    private final TaskProgressService taskProgressService;
    private final MaterialParseWorker materialParseWorker;
    private final TaskExecutor taskExecutor;
    private final ResumeProfileMapper resumeProfileMapper;
    private final JdProfileMapper jdProfileMapper;
    private final SourcePackageMapper sourcePackageMapper;
    private final ObjectMapper objectMapper;

    public MaterialParseServiceImpl(
            InterviewTaskService interviewTaskService,
            TaskProgressService taskProgressService,
            MaterialParseWorker materialParseWorker,
            TaskExecutor taskExecutor,
            ResumeProfileMapper resumeProfileMapper,
            JdProfileMapper jdProfileMapper,
            SourcePackageMapper sourcePackageMapper,
            ObjectMapper objectMapper
    ) {
        this.interviewTaskService = interviewTaskService;
        this.taskProgressService = taskProgressService;
        this.materialParseWorker = materialParseWorker;
        this.taskExecutor = taskExecutor;
        this.resumeProfileMapper = resumeProfileMapper;
        this.jdProfileMapper = jdProfileMapper;
        this.sourcePackageMapper = sourcePackageMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    public TaskProgressResponse startParseTask(String taskId) {
        var task = interviewTaskService.getTask(taskId);
        if (task.getStatus() == TaskStatus.PARSING) {
            return taskProgressService.getProgress(taskId);
        }

        TaskProgressResponse progress = taskProgressService.updateProgress(
                taskId,
                TaskStatus.PARSING,
                15,
                "QUEUED",
                "解析任务已进入后台队列",
                null
        );
        taskExecutor.execute(() -> materialParseWorker.parse(taskId));
        return progress;
    }

    @Override
    public TaskProgressResponse getParseProgress(String taskId) {
        interviewTaskService.getTask(taskId);
        return taskProgressService.getProgress(taskId);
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
        JdProfile jdProfile = jdProfileMapper.selectOne(new LambdaQueryWrapper<JdProfile>()
                .eq(JdProfile::getTaskId, taskId)
                .last("limit 1"));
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
                jdProfile == null ? null : new JdParseResponse(
                        jdProfile.getMaterialFileId(),
                        jdProfile.getRawText(),
                        jdProfile.getMatchSummary()
                ),
                sourcePackages,
                resumeProfile.getUpdatedAt()
        );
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
