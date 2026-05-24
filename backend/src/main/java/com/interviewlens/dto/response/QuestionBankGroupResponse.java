package com.interviewlens.dto.response;

import java.util.List;

public record QuestionBankGroupResponse(
        String groupKey,
        String title,
        List<QuestionBankItemResponse> items
) {
}
