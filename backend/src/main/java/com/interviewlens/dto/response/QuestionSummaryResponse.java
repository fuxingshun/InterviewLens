package com.interviewlens.dto.response;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interviewlens.entity.InterviewQuestion;
import java.time.Instant;
import java.util.List;

public record QuestionSummaryResponse(
        String id,
        String taskId,
        String title,
        String questionText,
        String questionType,
        String difficulty,
        String sourceBasis,
        List<String> competencyPoints,
        List<String> followUpDirections,
        String priority,
        String status,
        Integer sourceOrder,
        Instant createdAt
) {

    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {
    };

    public static QuestionSummaryResponse from(InterviewQuestion question, ObjectMapper objectMapper) {
        return new QuestionSummaryResponse(
                question.getId(),
                question.getTaskId(),
                question.getTitle(),
                question.getQuestionText(),
                question.getQuestionType(),
                question.getDifficulty(),
                question.getSourceBasis(),
                readStringList(question.getCompetencyPointsJson(), objectMapper),
                readStringList(question.getFollowUpDirectionsJson(), objectMapper),
                question.getPriority(),
                question.getStatus(),
                question.getSourceOrder(),
                question.getCreatedAt()
        );
    }

    private static List<String> readStringList(String json, ObjectMapper objectMapper) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, STRING_LIST_TYPE);
        } catch (JsonProcessingException exception) {
            return List.of();
        }
    }
}
