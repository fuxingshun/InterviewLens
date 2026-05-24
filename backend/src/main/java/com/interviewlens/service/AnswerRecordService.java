package com.interviewlens.service;

import com.interviewlens.entity.AnswerRecord;
import java.util.List;

public interface AnswerRecordService {

    List<AnswerRecord> listBySessionId(String sessionId);

    AnswerRecord createPendingQuestion(String sessionId, String questionText);

    AnswerRecord completePendingAnswer(String sessionId, String userAnswer, String aiFollowUp);
}
