package com.interviewlens.service;

import com.interviewlens.dto.request.QuestionGenerateRequest;
import com.interviewlens.dto.response.QuestionBankGroupResponse;
import java.util.List;

public interface QuestionBankService {

    List<QuestionBankGroupResponse> generateQuestionBank(String taskId, QuestionGenerateRequest request);

    List<QuestionBankGroupResponse> generateQuestionBank(
            String taskId,
            QuestionGenerateRequest request,
            QuestionBankGenerationListener listener
    );

    List<QuestionBankGroupResponse> getQuestionBank(String taskId);
}
