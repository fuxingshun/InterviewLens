package com.interviewlens.service;

import com.interviewlens.dto.response.QuestionBankGroupResponse;
import com.interviewlens.dto.response.QuestionSummaryResponse;
import java.util.List;

public interface QuestionBankGenerationListener {

    QuestionBankGenerationListener NOOP = new QuestionBankGenerationListener() {
    };

    default void onStage(String stage, int progress, String message, List<QuestionBankGroupResponse> questionBank) {
    }

    default void onQuestionSaved(int generatedCount, int targetCount, QuestionSummaryResponse question, List<QuestionBankGroupResponse> questionBank) {
    }

    default void onAnswerSaved(int generatedCount, int targetCount, QuestionSummaryResponse question, List<QuestionBankGroupResponse> questionBank) {
    }
}
