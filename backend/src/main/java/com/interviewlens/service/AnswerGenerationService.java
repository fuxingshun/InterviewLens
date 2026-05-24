package com.interviewlens.service;

import com.interviewlens.dto.response.ReferenceAnswerResponse;

public interface AnswerGenerationService {

    ReferenceAnswerResponse generateAnswer(String questionId);
}
