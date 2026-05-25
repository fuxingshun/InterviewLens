package com.interviewlens.service.impl;

import com.interviewlens.common.error.BusinessException;
import com.interviewlens.dto.request.QuestionBankMarkdownGenerateRequest;
import com.interviewlens.dto.response.QuestionBankGenerationEventResponse;
import com.interviewlens.dto.response.QuestionBankGenerationJobResponse;
import com.interviewlens.dto.response.QuestionBankGroupResponse;
import com.interviewlens.service.GeneratedQuestionBankMarkdown;
import com.interviewlens.service.QuestionBankGenerationJobService;
import com.interviewlens.service.QuestionBankMarkdownService;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
public class QuestionBankGenerationJobServiceImpl implements QuestionBankGenerationJobService {

    private static final long SSE_TIMEOUT_MILLIS = 30L * 60L * 1000L;

    private final QuestionBankMarkdownService questionBankMarkdownService;
    private final TaskExecutor taskExecutor;
    private final ConcurrentHashMap<String, JobState> jobs = new ConcurrentHashMap<>();

    public QuestionBankGenerationJobServiceImpl(
            QuestionBankMarkdownService questionBankMarkdownService,
            TaskExecutor taskExecutor
    ) {
        this.questionBankMarkdownService = questionBankMarkdownService;
        this.taskExecutor = taskExecutor;
    }

    @Override
    public QuestionBankGenerationJobResponse startGeneration(String taskId, QuestionBankMarkdownGenerateRequest request) {
        String jobId = UUID.randomUUID().toString();
        JobState state = new JobState(jobId, taskId, request);
        jobs.put(jobId, state);
        publish(state, "RUNNING", 1, "QUEUED", "Markdown 题库生成任务已进入后台队列", List.of());
        taskExecutor.execute(() -> runGeneration(state));
        return new QuestionBankGenerationJobResponse(jobId);
    }

    @Override
    public SseEmitter streamGeneration(String jobId) {
        JobState state = jobs.get(jobId);
        if (state == null) {
            throw BusinessException.notFound("Question bank generation job not found");
        }

        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MILLIS);
        state.emitters.add(emitter);
        emitter.onCompletion(() -> state.emitters.remove(emitter));
        emitter.onTimeout(() -> state.emitters.remove(emitter));
        emitter.onError(error -> state.emitters.remove(emitter));
        send(emitter, state.latestEvent);
        if (isTerminal(state.latestEvent.status())) {
            emitter.complete();
        }
        return emitter;
    }

    @Override
    public GeneratedQuestionBankMarkdown getGeneratedMarkdown(String jobId) {
        JobState state = jobs.get(jobId);
        if (state == null || state.generatedMarkdown == null) {
            throw BusinessException.notFound("Generated Markdown question bank not found");
        }
        if (!Files.exists(state.generatedMarkdown.path())) {
            throw BusinessException.notFound("Generated Markdown file not found");
        }
        return state.generatedMarkdown;
    }

    private void runGeneration(JobState state) {
        if (!state.started.compareAndSet(false, true)) {
            return;
        }
        try {
            int count = state.request == null ? 15 : state.request.normalizedCount();
            publish(state, "RUNNING", 12, "CONTEXT_BUILDING", "正在整理简历、源码和 JD 上下文", List.of());
            publish(state, "RUNNING", 28, "MARKDOWN_GENERATING", "正在一次性生成 " + count + " 道题和参考答案", List.of());
            GeneratedQuestionBankMarkdown markdown = questionBankMarkdownService.generateMarkdown(state.taskId, count);
            state.generatedMarkdown = markdown;
            publish(state, "COMPLETED", 100, "COMPLETED", "Markdown 题库已生成，可下载文件", List.of());
        } catch (RuntimeException exception) {
            String message = exception instanceof BusinessException ? exception.getMessage() : "题库生成失败，请稍后重试";
            publish(state, "FAILED", 100, "FAILED", message, List.of());
        } finally {
            completeEmitters(state);
        }
    }

    private void publish(
            JobState state,
            String status,
            int progress,
            String stage,
            String message,
            List<QuestionBankGroupResponse> questionBank
    ) {
        QuestionBankGenerationEventResponse event = new QuestionBankGenerationEventResponse(
                state.jobId,
                state.taskId,
                status,
                Math.max(0, Math.min(100, progress)),
                stage,
                message,
                questionBank,
                state.generatedMarkdown == null ? null : "/api/tasks/" + state.taskId + "/question-bank/markdown-download/" + state.jobId,
                state.generatedMarkdown == null ? null : state.generatedMarkdown.fileName(),
                Instant.now()
        );
        state.latestEvent = event;
        for (SseEmitter emitter : state.emitters) {
            send(emitter, event);
        }
    }

    private static void send(SseEmitter emitter, QuestionBankGenerationEventResponse event) {
        try {
            emitter.send(SseEmitter.event()
                    .name("progress")
                    .data(event));
        } catch (IOException | IllegalStateException exception) {
            emitter.complete();
        }
    }

    private static void completeEmitters(JobState state) {
        for (SseEmitter emitter : state.emitters) {
            emitter.complete();
        }
        state.emitters.clear();
    }

    private static boolean isTerminal(String status) {
        return "COMPLETED".equals(status) || "PARTIAL_COMPLETED".equals(status) || "FAILED".equals(status);
    }

    private static final class JobState {
        private final String jobId;
        private final String taskId;
        private final QuestionBankMarkdownGenerateRequest request;
        private final AtomicBoolean started = new AtomicBoolean(false);
        private final CopyOnWriteArrayList<SseEmitter> emitters = new CopyOnWriteArrayList<>();
        private volatile QuestionBankGenerationEventResponse latestEvent;
        private volatile GeneratedQuestionBankMarkdown generatedMarkdown;

        private JobState(String jobId, String taskId, QuestionBankMarkdownGenerateRequest request) {
            this.jobId = jobId;
            this.taskId = taskId;
            this.request = request;
        }
    }
}
