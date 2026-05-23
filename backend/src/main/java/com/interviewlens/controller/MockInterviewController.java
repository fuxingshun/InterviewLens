package com.interviewlens.controller;

import com.interviewlens.common.api.ApiResponse;
import com.interviewlens.dto.request.GenerateAnswerDraftRequest;
import com.interviewlens.dto.request.GenerateMockQuestionRequest;
import com.interviewlens.dto.response.AnswerDraftResponse;
import com.interviewlens.dto.response.ConversationMessageResponse;
import com.interviewlens.service.MockInterviewService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tasks/{taskId}/mock-interview")
public class MockInterviewController {

    private final MockInterviewService mockInterviewService;

    public MockInterviewController(MockInterviewService mockInterviewService) {
        this.mockInterviewService = mockInterviewService;
    }

    @PostMapping("/messages")
    public ApiResponse<ConversationMessageResponse> generateNextQuestion(
            @PathVariable String taskId,
            @Valid @RequestBody GenerateMockQuestionRequest request
    ) {
        return ApiResponse.ok(mockInterviewService.generateNextQuestion(taskId, request));
    }

    @PostMapping("/answer-draft")
    public ApiResponse<AnswerDraftResponse> generateAnswerDraft(
            @PathVariable String taskId,
            @Valid @RequestBody GenerateAnswerDraftRequest request
    ) {
        return ApiResponse.ok(mockInterviewService.generateAnswerDraft(taskId, request));
    }
}
