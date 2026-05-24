package com.interviewlens.dto.response;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interviewlens.dto.llm.GeneratedHighRiskQuestion;
import com.interviewlens.dto.llm.GeneratedScoreDimension;
import com.interviewlens.entity.AnswerRecord;
import com.interviewlens.entity.InterviewReport;
import java.time.Instant;
import java.util.List;
import org.springframework.util.StringUtils;

public record InterviewReportResponse(
        String id,
        String taskId,
        String sessionId,
        Integer overallScore,
        List<ScoreDimensionResponse> dimensionScores,
        List<HighRiskQuestionResponse> highRiskQuestions,
        String weaknessSummary,
        String reviewPlan,
        String reportMarkdown,
        Instant createdAt,
        List<AnswerRecordResponse> records
) {

    private static final TypeReference<List<GeneratedScoreDimension>> DIMENSION_TYPE = new TypeReference<>() {
    };
    private static final TypeReference<List<GeneratedHighRiskQuestion>> RISK_TYPE = new TypeReference<>() {
    };

    public static InterviewReportResponse from(
            InterviewReport report,
            List<AnswerRecord> records,
            ObjectMapper objectMapper
    ) {
        return new InterviewReportResponse(
                report.getId(),
                report.getTaskId(),
                report.getSessionId(),
                report.getOverallScore(),
                readDimensions(report.getDimensionScoresJson(), objectMapper),
                readRisks(report.getHighRiskQuestionsJson(), objectMapper),
                report.getWeaknessSummary(),
                report.getReviewPlan(),
                report.getReportMarkdown(),
                report.getCreatedAt(),
                records.stream().map(AnswerRecordResponse::from).toList()
        );
    }

    private static List<ScoreDimensionResponse> readDimensions(String json, ObjectMapper objectMapper) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, DIMENSION_TYPE).stream()
                    .map(ScoreDimensionResponse::from)
                    .toList();
        } catch (JsonProcessingException exception) {
            return List.of();
        }
    }

    private static List<HighRiskQuestionResponse> readRisks(String json, ObjectMapper objectMapper) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, RISK_TYPE).stream()
                    .map(HighRiskQuestionResponse::from)
                    .toList();
        } catch (JsonProcessingException exception) {
            return List.of();
        }
    }
}
