package com.interviewlens.service;

import com.interviewlens.dto.llm.GeneratedSessionScore;
import com.interviewlens.dto.response.TaskParseResultResponse;
import com.interviewlens.entity.AnswerRecord;
import com.interviewlens.entity.MockSession;
import java.util.List;

public interface ScoringService {

    GeneratedSessionScore scoreSession(
            MockSession session,
            TaskParseResultResponse parseResult,
            List<AnswerRecord> answeredRecords
    );
}
