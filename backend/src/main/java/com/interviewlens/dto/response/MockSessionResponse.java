package com.interviewlens.dto.response;

import com.interviewlens.entity.AnswerRecord;
import com.interviewlens.entity.MockSession;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.util.StringUtils;

public record MockSessionResponse(
        String id,
        String taskId,
        String userId,
        String status,
        String currentQuestionId,
        Instant startedAt,
        Instant endedAt,
        List<AnswerRecordResponse> records,
        List<ConversationMessageResponse> messages
) {

    public static MockSessionResponse from(MockSession session, List<AnswerRecord> records) {
        return new MockSessionResponse(
                session.getId(),
                session.getTaskId(),
                session.getUserId(),
                session.getStatus(),
                session.getCurrentQuestionId(),
                session.getStartedAt(),
                session.getEndedAt(),
                records.stream().map(AnswerRecordResponse::from).toList(),
                toMessages(records)
        );
    }

    private static List<ConversationMessageResponse> toMessages(List<AnswerRecord> records) {
        List<ConversationMessageResponse> messages = new ArrayList<>();
        String lastAiMessage = null;
        for (AnswerRecord record : records) {
            lastAiMessage = addAiMessage(messages, lastAiMessage, record.getQuestionText());
            if (StringUtils.hasText(record.getUserAnswer())) {
                messages.add(new ConversationMessageResponse("USER", record.getUserAnswer().trim()));
            }
            lastAiMessage = addAiMessage(messages, lastAiMessage, record.getAiFollowUp());
        }
        return messages;
    }

    private static String addAiMessage(
            List<ConversationMessageResponse> messages,
            String lastAiMessage,
            String content
    ) {
        if (!StringUtils.hasText(content)) {
            return lastAiMessage;
        }
        String normalized = content.trim();
        if (!normalized.equals(lastAiMessage)) {
            messages.add(new ConversationMessageResponse("AI", normalized));
        }
        return normalized;
    }
}
