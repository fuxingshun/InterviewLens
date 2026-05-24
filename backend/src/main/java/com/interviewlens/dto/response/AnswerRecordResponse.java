package com.interviewlens.dto.response;

import com.interviewlens.entity.AnswerRecord;
import java.time.Instant;

public record AnswerRecordResponse(
        String id,
        String questionId,
        String questionText,
        String userAnswer,
        String aiFollowUp,
        Integer scoreTotal,
        String scoreJson,
        String improvementAdvice,
        String betterAnswer,
        Instant createdAt
) {

    public static AnswerRecordResponse from(AnswerRecord record) {
        return new AnswerRecordResponse(
                record.getId(),
                record.getQuestionId(),
                record.getQuestionText(),
                record.getUserAnswer(),
                record.getAiFollowUp(),
                record.getScoreTotal(),
                record.getScoreJson(),
                record.getImprovementAdvice(),
                record.getBetterAnswer(),
                record.getCreatedAt()
        );
    }
}
