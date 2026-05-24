package com.interviewlens.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.interviewlens.common.error.BusinessException;
import com.interviewlens.entity.AnswerRecord;
import com.interviewlens.mapper.AnswerRecordMapper;
import com.interviewlens.service.AnswerRecordService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class AnswerRecordServiceImpl implements AnswerRecordService {

    private final AnswerRecordMapper answerRecordMapper;

    public AnswerRecordServiceImpl(AnswerRecordMapper answerRecordMapper) {
        this.answerRecordMapper = answerRecordMapper;
    }

    @Override
    public List<AnswerRecord> listBySessionId(String sessionId) {
        return answerRecordMapper.selectList(new LambdaQueryWrapper<AnswerRecord>()
                .eq(AnswerRecord::getSessionId, sessionId)
                .orderByAsc(AnswerRecord::getCreatedAt));
    }

    @Override
    @Transactional
    public AnswerRecord createPendingQuestion(String sessionId, String questionText) {
        if (!StringUtils.hasText(questionText)) {
            throw BusinessException.badRequest("Question text is required");
        }
        AnswerRecord record = new AnswerRecord();
        record.setId(UUID.randomUUID().toString());
        record.setSessionId(sessionId);
        record.setQuestionText(questionText.trim());
        record.setCreatedAt(Instant.now());
        answerRecordMapper.insert(record);
        return record;
    }

    @Override
    @Transactional
    public AnswerRecord completePendingAnswer(String sessionId, String userAnswer, String aiFollowUp) {
        if (!StringUtils.hasText(userAnswer)) {
            throw BusinessException.badRequest("Answer is required");
        }
        AnswerRecord pending = answerRecordMapper.selectOne(new LambdaQueryWrapper<AnswerRecord>()
                .eq(AnswerRecord::getSessionId, sessionId)
                .isNull(AnswerRecord::getUserAnswer)
                .orderByDesc(AnswerRecord::getCreatedAt)
                .last("limit 1"));
        if (pending == null) {
            throw BusinessException.badRequest("No pending mock interview question");
        }
        pending.setUserAnswer(userAnswer.trim());
        pending.setAiFollowUp(StringUtils.hasText(aiFollowUp) ? aiFollowUp.trim() : null);
        answerRecordMapper.updateById(pending);
        return pending;
    }
}
