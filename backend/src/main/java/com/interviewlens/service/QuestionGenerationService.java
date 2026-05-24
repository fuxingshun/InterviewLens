package com.interviewlens.service;

import com.interviewlens.dto.request.QuestionGenerateRequest;
import com.interviewlens.dto.response.QuestionDetailResponse;
import com.interviewlens.dto.response.QuestionSummaryResponse;
import java.util.List;

public interface QuestionGenerationService {

    List<QuestionSummaryResponse> generateQuestions(String taskId, QuestionGenerateRequest request);

    List<QuestionSummaryResponse> listQuestions(String taskId, String questionType, String difficulty, String sourceBasis);

    QuestionDetailResponse getQuestion(String questionId);
}
