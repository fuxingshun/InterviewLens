package com.interviewlens.dto.llm;

import java.util.List;

public record GeneratedQuestionSet(
        List<GeneratedQuestionItem> questions
) {
}
