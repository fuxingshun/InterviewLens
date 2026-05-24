package com.interviewlens.controller;

import com.interviewlens.common.api.ApiResponse;
import com.interviewlens.dto.request.QuestionGenerateRequest;
import com.interviewlens.dto.response.QuestionDetailResponse;
import com.interviewlens.dto.response.QuestionSummaryResponse;
import com.interviewlens.dto.response.ReferenceAnswerResponse;
import com.interviewlens.service.AnswerGenerationService;
import com.interviewlens.service.QuestionGenerationService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class QuestionController {

    private final QuestionGenerationService questionGenerationService;
    private final AnswerGenerationService answerGenerationService;

    public QuestionController(
            QuestionGenerationService questionGenerationService,
            AnswerGenerationService answerGenerationService
    ) {
        this.questionGenerationService = questionGenerationService;
        this.answerGenerationService = answerGenerationService;
    }

    @PostMapping("/tasks/{taskId}/questions/generate")
    public ApiResponse<List<QuestionSummaryResponse>> generateQuestions(
            @PathVariable String taskId,
            @Valid @RequestBody(required = false) QuestionGenerateRequest request
    ) {
        return ApiResponse.ok(questionGenerationService.generateQuestions(taskId, request));
    }

    @GetMapping("/tasks/{taskId}/questions")
    public ApiResponse<List<QuestionSummaryResponse>> listQuestions(
            @PathVariable String taskId,
            @RequestParam(required = false) String questionType,
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) String sourceBasis
    ) {
        return ApiResponse.ok(questionGenerationService.listQuestions(taskId, questionType, difficulty, sourceBasis));
    }

    @GetMapping("/questions/{questionId}")
    public ApiResponse<QuestionDetailResponse> getQuestion(@PathVariable String questionId) {
        return ApiResponse.ok(questionGenerationService.getQuestion(questionId));
    }

    @PostMapping("/questions/{questionId}/answer/generate")
    public ApiResponse<ReferenceAnswerResponse> generateAnswer(@PathVariable String questionId) {
        return ApiResponse.ok(answerGenerationService.generateAnswer(questionId));
    }
}
