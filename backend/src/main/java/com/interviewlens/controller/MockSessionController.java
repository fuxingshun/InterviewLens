package com.interviewlens.controller;

import com.interviewlens.common.api.ApiResponse;
import com.interviewlens.dto.request.SubmitMockAnswerRequest;
import com.interviewlens.dto.response.MockSessionResponse;
import com.interviewlens.service.MockSessionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class MockSessionController {

    private final MockSessionService mockSessionService;

    public MockSessionController(MockSessionService mockSessionService) {
        this.mockSessionService = mockSessionService;
    }

    @PostMapping("/tasks/{taskId}/mock-sessions")
    public ApiResponse<MockSessionResponse> createSession(@PathVariable String taskId) {
        return ApiResponse.ok(mockSessionService.createSession(taskId));
    }

    @GetMapping("/mock-sessions/{sessionId}")
    public ApiResponse<MockSessionResponse> getSession(@PathVariable String sessionId) {
        return ApiResponse.ok(mockSessionService.getSession(sessionId));
    }

    @PostMapping("/mock-sessions/{sessionId}/answers")
    public ApiResponse<MockSessionResponse> submitAnswer(
            @PathVariable String sessionId,
            @Valid @RequestBody SubmitMockAnswerRequest request
    ) {
        return ApiResponse.ok(mockSessionService.submitAnswer(sessionId, request));
    }

    @PostMapping("/mock-sessions/{sessionId}/end")
    public ApiResponse<MockSessionResponse> endSession(@PathVariable String sessionId) {
        return ApiResponse.ok(mockSessionService.endSession(sessionId));
    }
}
