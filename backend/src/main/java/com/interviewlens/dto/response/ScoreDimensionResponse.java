package com.interviewlens.dto.response;

import com.interviewlens.dto.llm.GeneratedScoreDimension;

public record ScoreDimensionResponse(
        String key,
        String name,
        Integer score,
        String reason
) {

    public static ScoreDimensionResponse from(GeneratedScoreDimension dimension) {
        if (dimension == null) {
            return null;
        }
        return new ScoreDimensionResponse(
                dimension.key(),
                dimension.name(),
                dimension.score(),
                dimension.reason()
        );
    }
}
