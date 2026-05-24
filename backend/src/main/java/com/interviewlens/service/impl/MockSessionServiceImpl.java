package com.interviewlens.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.interviewlens.common.error.BusinessException;
import com.interviewlens.dto.request.ConversationMessageRequest;
import com.interviewlens.dto.request.GenerateMockQuestionRequest;
import com.interviewlens.dto.request.SubmitMockAnswerRequest;
import com.interviewlens.dto.response.ConversationMessageResponse;
import com.interviewlens.dto.response.MockSessionResponse;
import com.interviewlens.entity.AnswerRecord;
import com.interviewlens.entity.InterviewTask;
import com.interviewlens.entity.MockSession;
import com.interviewlens.mapper.InterviewTaskMapper;
import com.interviewlens.mapper.MockSessionMapper;
import com.interviewlens.service.AnswerRecordService;
import com.interviewlens.service.MockInterviewService;
import com.interviewlens.service.MockSessionService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class MockSessionServiceImpl implements MockSessionService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_COMPLETED = "COMPLETED";

    private final MockSessionMapper mockSessionMapper;
    private final InterviewTaskMapper interviewTaskMapper;
    private final AnswerRecordService answerRecordService;
    private final MockInterviewService mockInterviewService;

    public MockSessionServiceImpl(
            MockSessionMapper mockSessionMapper,
            InterviewTaskMapper interviewTaskMapper,
            AnswerRecordService answerRecordService,
            MockInterviewService mockInterviewService
    ) {
        this.mockSessionMapper = mockSessionMapper;
        this.interviewTaskMapper = interviewTaskMapper;
        this.answerRecordService = answerRecordService;
        this.mockInterviewService = mockInterviewService;
    }

    @Override
    @Transactional
    public MockSessionResponse createSession(String taskId) {
        InterviewTask task = interviewTaskMapper.selectById(taskId);
        if (task == null) {
            throw BusinessException.notFound("Task not found");
        }
        MockSession activeSession = mockSessionMapper.selectOne(new LambdaQueryWrapper<MockSession>()
                .eq(MockSession::getTaskId, taskId)
                .eq(MockSession::getStatus, STATUS_ACTIVE)
                .orderByDesc(MockSession::getStartedAt)
                .last("limit 1"));
        if (activeSession != null) {
            return getSession(activeSession.getId());
        }
        MockSession latestSession = mockSessionMapper.selectOne(new LambdaQueryWrapper<MockSession>()
                .eq(MockSession::getTaskId, taskId)
                .orderByDesc(MockSession::getStartedAt)
                .last("limit 1"));
        if (latestSession != null) {
            mockSessionMapper.update(null, new LambdaUpdateWrapper<MockSession>()
                    .eq(MockSession::getId, latestSession.getId())
                    .set(MockSession::getStatus, STATUS_ACTIVE)
                    .set(MockSession::getEndedAt, null));
            return getSession(latestSession.getId());
        }

        ConversationMessageResponse openingQuestion = mockInterviewService.generateNextQuestion(
                taskId,
                new GenerateMockQuestionRequest(List.of())
        );

        MockSession session = new MockSession();
        session.setId(UUID.randomUUID().toString());
        session.setTaskId(taskId);
        session.setUserId(task.getUserId());
        session.setStatus(STATUS_ACTIVE);
        session.setStartedAt(Instant.now());
        mockSessionMapper.insert(session);

        AnswerRecord pendingQuestion = answerRecordService.createPendingQuestion(session.getId(), openingQuestion.content());
        session.setCurrentQuestionId(pendingQuestion.getId());
        mockSessionMapper.updateById(session);

        return getSession(session.getId());
    }

    @Override
    public MockSessionResponse getSession(String sessionId) {
        MockSession session = loadSession(sessionId);
        return MockSessionResponse.from(session, answerRecordService.listBySessionId(sessionId));
    }

    @Override
    @Transactional
    public MockSessionResponse submitAnswer(String sessionId, SubmitMockAnswerRequest request) {
        MockSession session = loadSession(sessionId);
        if (!STATUS_ACTIVE.equals(session.getStatus())) {
            throw BusinessException.badRequest("Mock interview session is not active");
        }
        List<AnswerRecord> recordsBeforeAnswer = answerRecordService.listBySessionId(sessionId);
        List<ConversationMessageRequest> messages = toConversationMessages(recordsBeforeAnswer);
        messages.add(new ConversationMessageRequest("USER", request.answer().trim()));

        ConversationMessageResponse nextQuestion = mockInterviewService.generateNextQuestion(
                session.getTaskId(),
                new GenerateMockQuestionRequest(messages)
        );
        answerRecordService.completePendingAnswer(sessionId, request.answer(), nextQuestion.content());
        AnswerRecord pendingQuestion = answerRecordService.createPendingQuestion(sessionId, nextQuestion.content());
        session.setCurrentQuestionId(pendingQuestion.getId());
        mockSessionMapper.updateById(session);

        return getSession(sessionId);
    }

    @Override
    @Transactional
    public MockSessionResponse endSession(String sessionId) {
        MockSession session = loadSession(sessionId);
        if (STATUS_ACTIVE.equals(session.getStatus())) {
            session.setStatus(STATUS_COMPLETED);
            session.setEndedAt(Instant.now());
            mockSessionMapper.updateById(session);
        }
        return getSession(sessionId);
    }

    private MockSession loadSession(String sessionId) {
        if (!StringUtils.hasText(sessionId)) {
            throw BusinessException.badRequest("Session id is required");
        }
        MockSession session = mockSessionMapper.selectById(sessionId);
        if (session == null) {
            throw BusinessException.notFound("Mock interview session not found");
        }
        return session;
    }

    private static List<ConversationMessageRequest> toConversationMessages(List<AnswerRecord> records) {
        List<ConversationMessageRequest> messages = new ArrayList<>();
        String lastAiMessage = null;
        for (AnswerRecord record : records) {
            lastAiMessage = addAiMessage(messages, lastAiMessage, record.getQuestionText());
            if (StringUtils.hasText(record.getUserAnswer())) {
                messages.add(new ConversationMessageRequest("USER", record.getUserAnswer().trim()));
            }
            lastAiMessage = addAiMessage(messages, lastAiMessage, record.getAiFollowUp());
        }
        return messages;
    }

    private static String addAiMessage(
            List<ConversationMessageRequest> messages,
            String lastAiMessage,
            String content
    ) {
        if (!StringUtils.hasText(content)) {
            return lastAiMessage;
        }
        String normalized = content.trim();
        if (!normalized.equals(lastAiMessage)) {
            messages.add(new ConversationMessageRequest("AI", normalized));
        }
        return normalized;
    }
}
