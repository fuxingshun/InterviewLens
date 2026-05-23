package com.interviewlens.service;

import com.interviewlens.dto.request.GenerateAnswerDraftRequest;
import com.interviewlens.dto.request.GenerateMockQuestionRequest;
import com.interviewlens.dto.response.AnswerDraftResponse;
import com.interviewlens.dto.response.ConversationMessageResponse;

public interface MockInterviewService {

    ConversationMessageResponse generateNextQuestion(String taskId, GenerateMockQuestionRequest request);

    AnswerDraftResponse generateAnswerDraft(String taskId, GenerateAnswerDraftRequest request);
}
