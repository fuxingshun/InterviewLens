package com.interviewlens.dto.response;

import com.interviewlens.common.util.ReferenceAnswerTextSanitizer;
import com.interviewlens.entity.ReferenceAnswer;
import java.time.Instant;

public record ReferenceAnswerResponse(
        String id,
        String questionId,
        String answerType,
        String directAnswer,
        String detailAnswer,
        String projectRelation,
        String caveats,
        Instant createdAt,
        Instant updatedAt
) {

    public static ReferenceAnswerResponse from(ReferenceAnswer answer) {
        if (answer == null) {
            return null;
        }
        return new ReferenceAnswerResponse(
                answer.getId(),
                answer.getQuestionId(),
                answer.getAnswerType(),
                ReferenceAnswerTextSanitizer.directAnswer(answer.getDirectAnswer()),
                ReferenceAnswerTextSanitizer.detailAnswer(answer.getDetailAnswer()),
                ReferenceAnswerTextSanitizer.projectRelation(answer.getProjectRelation()),
                ReferenceAnswerTextSanitizer.caveats(answer.getCaveats()),
                answer.getCreatedAt(),
                answer.getUpdatedAt()
        );
    }
}
