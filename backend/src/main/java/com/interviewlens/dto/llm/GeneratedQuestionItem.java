package com.interviewlens.dto.llm;

import java.util.List;

public record GeneratedQuestionItem(
        String title,
        String questionText,
        String questionType,
        String difficulty,
        String sourceBasis,
        List<String> competencyPoints,
        List<String> followUpDirections,
        String priority,
        Integer sourceOrder
) {
}
