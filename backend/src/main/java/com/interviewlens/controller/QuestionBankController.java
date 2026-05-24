package com.interviewlens.controller;

import com.interviewlens.common.api.ApiResponse;
import com.interviewlens.dto.request.QuestionGenerateRequest;
import com.interviewlens.dto.response.QuestionBankGroupResponse;
import com.interviewlens.service.QuestionBankService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class QuestionBankController {

    private final QuestionBankService questionBankService;

    public QuestionBankController(QuestionBankService questionBankService) {
        this.questionBankService = questionBankService;
    }

    @PostMapping("/tasks/{taskId}/question-bank/generate")
    public ApiResponse<List<QuestionBankGroupResponse>> generateQuestionBank(
            @PathVariable String taskId,
            @Valid @RequestBody(required = false) QuestionGenerateRequest request
    ) {
        return ApiResponse.ok(questionBankService.generateQuestionBank(taskId, request));
    }

    @GetMapping("/tasks/{taskId}/question-bank")
    public ApiResponse<List<QuestionBankGroupResponse>> getQuestionBank(@PathVariable String taskId) {
        return ApiResponse.ok(questionBankService.getQuestionBank(taskId));
    }
}
