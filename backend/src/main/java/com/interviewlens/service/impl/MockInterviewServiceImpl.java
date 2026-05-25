package com.interviewlens.service.impl;

import com.interviewlens.dto.request.ConversationMessageRequest;
import com.interviewlens.dto.request.GenerateAnswerDraftRequest;
import com.interviewlens.dto.request.GenerateMockQuestionRequest;
import com.interviewlens.dto.response.AnswerDraftResponse;
import com.interviewlens.dto.response.ConversationMessageResponse;
import com.interviewlens.dto.response.SourcePackageParseResponse;
import com.interviewlens.dto.response.TaskParseResultResponse;
import com.interviewlens.llm.LlmClient;
import com.interviewlens.parser.ResumeOutlineExtractor;
import com.interviewlens.parser.ResumeQuestionFocusExtractor;
import com.interviewlens.service.MaterialParseService;
import com.interviewlens.service.MockInterviewService;
import com.interviewlens.service.PromptTemplateService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class MockInterviewServiceImpl implements MockInterviewService {

    private static final int MAX_CONVERSATION_CHARS = 4000;
    private static final String QUESTION_PROMPT = "mock-interview-question-system.md";
    private static final String ANSWER_PROMPT = "mock-interview-answer-system.md";

    private final MaterialParseService materialParseService;
    private final ResumeOutlineExtractor resumeOutlineExtractor;
    private final ResumeQuestionFocusExtractor resumeQuestionFocusExtractor;
    private final ResumeInterviewProgressPlanner resumeInterviewProgressPlanner;
    private final PromptTemplateService promptTemplateService;
    private final LlmClient llmClient;

    public MockInterviewServiceImpl(
            MaterialParseService materialParseService,
            ResumeOutlineExtractor resumeOutlineExtractor,
            ResumeQuestionFocusExtractor resumeQuestionFocusExtractor,
            ResumeInterviewProgressPlanner resumeInterviewProgressPlanner,
            PromptTemplateService promptTemplateService,
            LlmClient llmClient
    ) {
        this.materialParseService = materialParseService;
        this.resumeOutlineExtractor = resumeOutlineExtractor;
        this.resumeQuestionFocusExtractor = resumeQuestionFocusExtractor;
        this.resumeInterviewProgressPlanner = resumeInterviewProgressPlanner;
        this.promptTemplateService = promptTemplateService;
        this.llmClient = llmClient;
    }

    @Override
    public ConversationMessageResponse generateNextQuestion(String taskId, GenerateMockQuestionRequest request) {
        TaskParseResultResponse parseResult = materialParseService.getParseResult(taskId);
        String userPrompt = """
                # 候选人材料
                %s

                # 简历顺序大纲（专业技能优先）
                %s

                # 简历推进状态
                %s

                # 历史对话
                %s

                # 已问问题列表
                %s

                # 本次生成上下文
                generationRequestId: %s
                generatedAt: %s
                要求：这是一次新的面试题生成请求。即使候选人材料和历史对话与上次相同，也不要复用上一次的开场题或下一题。

                请生成下一句面试官提问。
                """.formatted(
                buildMaterialContext(parseResult),
                buildResumeOutlineContext(parseResult),
                buildResumeProgressContext(parseResult, request.messages()),
                buildConversationContext(request.messages()),
                buildAskedQuestionContext(request.messages()),
                UUID.randomUUID(),
                Instant.now()
        );
        String content = llmClient.generate(promptTemplateService.load(QUESTION_PROMPT), userPrompt);
        return new ConversationMessageResponse("AI", content);
    }

    @Override
    public AnswerDraftResponse generateAnswerDraft(String taskId, GenerateAnswerDraftRequest request) {
        TaskParseResultResponse parseResult = materialParseService.getParseResult(taskId);
        String userPrompt = """
                # 候选人材料
                %s

                # 当前面试官问题
                %s

                # 历史对话
                %s

                请生成一段候选人可直接参考的回答。
                """.formatted(
                buildMaterialContext(parseResult),
                request.question().trim(),
                buildConversationContext(request.messages())
        );
        String content = llmClient.generate(promptTemplateService.load(ANSWER_PROMPT), userPrompt);
        return new AnswerDraftResponse(content);
    }

    private String buildMaterialContext(TaskParseResultResponse parseResult) {
        StringBuilder builder = new StringBuilder();
        builder.append("任务ID: ").append(parseResult.taskId()).append('\n');
        builder.append("简历面试关注内容（专业技能优先，已排除教育经历、获奖证书、校园经历、个人信息等低相关内容）:\n")
                .append(resumeQuestionFocusExtractor.extractForPrompt(parseResult.resume().rawText()))
                .append("\n\n");
        if (parseResult.jd() != null && StringUtils.hasText(parseResult.jd().rawText())) {
            builder.append("目标岗位 JD:\n")
                    .append(limit(parseResult.jd().rawText(), 3000))
                    .append("\n\n");
        }
        builder.append("源码包摘要:\n");
        for (SourcePackageParseResponse sourcePackage : parseResult.sourcePackages()) {
            builder.append("- 项目名: ").append(sourcePackage.projectName()).append('\n');
            builder.append("  纳入文件数: ").append(sourcePackage.includedFileCount()).append('\n');
            builder.append("  跳过文件数: ").append(sourcePackage.skippedFileCount()).append('\n');
            builder.append("  关键文件: ").append(String.join(", ", sourcePackage.directoryEntries())).append('\n');
            if (!sourcePackage.riskItems().isEmpty()) {
                builder.append("  风险提示: ").append(String.join(", ", sourcePackage.riskItems())).append('\n');
            }
        }
        return builder.toString();
    }

    private String buildResumeOutlineContext(TaskParseResultResponse parseResult) {
        return resumeQuestionFocusExtractor.extractForPrompt(parseResult.resume().rawText());
    }

    private String buildResumeProgressContext(
            TaskParseResultResponse parseResult,
            List<ConversationMessageRequest> messages
    ) {
        return resumeInterviewProgressPlanner.formatProgress(
                resumeOutlineExtractor.extract(parseResult.resume().rawText()),
                messages
        );
    }

    private static String buildConversationContext(List<ConversationMessageRequest> messages) {
        if (messages == null || messages.isEmpty()) {
            return "暂无历史对话。";
        }

        StringBuilder builder = new StringBuilder();
        for (ConversationMessageRequest message : messages) {
            if (message == null || !StringUtils.hasText(message.role()) || !StringUtils.hasText(message.content())) {
                continue;
            }
            builder.append(message.role().trim()).append(": ").append(message.content().trim()).append('\n');
            if (builder.length() >= MAX_CONVERSATION_CHARS) {
                break;
            }
        }
        return limit(builder.toString(), MAX_CONVERSATION_CHARS);
    }

    private static String buildAskedQuestionContext(List<ConversationMessageRequest> messages) {
        if (messages == null || messages.isEmpty()) {
            return "暂无已问问题。";
        }

        StringBuilder builder = new StringBuilder();
        int index = 1;
        for (ConversationMessageRequest message : messages) {
            if (message == null || !"AI".equalsIgnoreCase(message.role()) || !StringUtils.hasText(message.content())) {
                continue;
            }
            builder.append(index)
                    .append(". ")
                    .append(limit(message.content().trim(), 220))
                    .append('\n');
            index++;
        }
        if (builder.isEmpty()) {
            return "暂无已问问题。";
        }
        builder.append("要求：下一问不得重复上述已问问题；如需继续同一主题，必须从候选人上一轮回答中选择更具体的细节追问。");
        return limit(builder.toString(), 2000);
    }

    private static String limit(String value, int maxChars) {
        if (value == null) {
            return "";
        }
        if (value.length() <= maxChars) {
            return value;
        }
        return value.substring(0, maxChars) + "\n[内容已截断]";
    }
}
