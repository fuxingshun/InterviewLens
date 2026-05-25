package com.interviewlens.controller;

import com.interviewlens.common.api.ApiResponse;
import com.interviewlens.common.error.BusinessException;
import com.interviewlens.dto.request.QuestionBankMarkdownGenerateRequest;
import com.interviewlens.dto.request.QuestionGenerateRequest;
import com.interviewlens.dto.response.QuestionBankGenerationJobResponse;
import com.interviewlens.dto.response.QuestionBankGroupResponse;
import com.interviewlens.service.GeneratedQuestionBankMarkdown;
import com.interviewlens.service.QuestionBankGenerationJobService;
import com.interviewlens.service.QuestionBankService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api")
public class QuestionBankController {

    private final QuestionBankService questionBankService;
    private final QuestionBankGenerationJobService questionBankGenerationJobService;

    public QuestionBankController(
            QuestionBankService questionBankService,
            QuestionBankGenerationJobService questionBankGenerationJobService
    ) {
        this.questionBankService = questionBankService;
        this.questionBankGenerationJobService = questionBankGenerationJobService;
    }

    @PostMapping("/tasks/{taskId}/question-bank/generate")
    public ApiResponse<List<QuestionBankGroupResponse>> generateQuestionBank(
            @PathVariable String taskId,
            @Valid @RequestBody(required = false) QuestionGenerateRequest request
    ) {
        return ApiResponse.ok(questionBankService.generateQuestionBank(taskId, request));
    }

    @PostMapping("/tasks/{taskId}/question-bank/generation-jobs")
    public ApiResponse<QuestionBankGenerationJobResponse> startQuestionBankGeneration(
            @PathVariable String taskId,
            @Valid @RequestBody(required = false) QuestionBankMarkdownGenerateRequest request
    ) {
        return ApiResponse.ok(questionBankGenerationJobService.startGeneration(taskId, request));
    }

    @GetMapping(path = "/tasks/{taskId}/question-bank/generation-stream/{jobId}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamQuestionBankGeneration(
            @PathVariable String taskId,
            @PathVariable String jobId
    ) {
        return questionBankGenerationJobService.streamGeneration(jobId);
    }

    @GetMapping("/tasks/{taskId}/question-bank")
    public ApiResponse<List<QuestionBankGroupResponse>> getQuestionBank(@PathVariable String taskId) {
        return ApiResponse.ok(questionBankService.getQuestionBank(taskId));
    }

    @GetMapping("/tasks/{taskId}/question-bank/markdown-download/{jobId}")
    public ResponseEntity<Resource> downloadQuestionBankMarkdown(
            @PathVariable String taskId,
            @PathVariable String jobId
    ) {
        GeneratedQuestionBankMarkdown markdown = questionBankGenerationJobService.getGeneratedMarkdown(jobId);
        if (!taskId.equals(markdown.taskId())) {
            throw BusinessException.notFound("Generated Markdown question bank not found");
        }
        Resource resource = new FileSystemResource(markdown.path());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + markdown.fileName() + "\"")
                .contentType(MediaType.valueOf("text/markdown;charset=UTF-8"))
                .body(resource);
    }
}
