package com.interviewlens.service;

import com.interviewlens.dto.request.QuestionBankMarkdownGenerateRequest;
import com.interviewlens.dto.response.QuestionBankGenerationJobResponse;
import com.interviewlens.service.GeneratedQuestionBankMarkdown;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface QuestionBankGenerationJobService {

    QuestionBankGenerationJobResponse startGeneration(String taskId, QuestionBankMarkdownGenerateRequest request);

    SseEmitter streamGeneration(String jobId);

    GeneratedQuestionBankMarkdown getGeneratedMarkdown(String jobId);
}
