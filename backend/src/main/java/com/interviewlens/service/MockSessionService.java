package com.interviewlens.service;

import com.interviewlens.dto.request.SubmitMockAnswerRequest;
import com.interviewlens.dto.response.MockSessionResponse;

public interface MockSessionService {

    MockSessionResponse createSession(String taskId);

    MockSessionResponse getSession(String sessionId);

    MockSessionResponse submitAnswer(String sessionId, SubmitMockAnswerRequest request);

    MockSessionResponse endSession(String sessionId);
}
