package com.interviewlens.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interviewlens.common.error.BusinessException;
import com.interviewlens.dto.llm.GeneratedQuestionItem;
import com.interviewlens.dto.llm.GeneratedQuestionSet;
import com.interviewlens.dto.request.QuestionGenerateRequest;
import com.interviewlens.dto.response.QuestionDetailResponse;
import com.interviewlens.dto.response.QuestionSummaryResponse;
import com.interviewlens.dto.response.SourcePackageParseResponse;
import com.interviewlens.dto.response.TaskParseResultResponse;
import com.interviewlens.entity.InterviewQuestion;
import com.interviewlens.entity.ReferenceAnswer;
import com.interviewlens.llm.LlmClient;
import com.interviewlens.mapper.InterviewQuestionMapper;
import com.interviewlens.mapper.ReferenceAnswerMapper;
import com.interviewlens.parser.ResumeQuestionFocusExtractor;
import com.interviewlens.service.MaterialParseService;
import com.interviewlens.service.PromptTemplateService;
import com.interviewlens.service.QuestionGenerationService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class QuestionGenerationServiceImpl implements QuestionGenerationService {

    private static final int MAX_JD_CONTEXT_CHARS = 3000;
    private static final int MAX_EXISTING_QUESTION_CONTEXT_CHARS = 2500;
    private static final String QUESTION_PROMPT = "question-generate-system.md";

    private final MaterialParseService materialParseService;
    private final ResumeQuestionFocusExtractor resumeQuestionFocusExtractor;
    private final PromptTemplateService promptTemplateService;
    private final LlmClient llmClient;
    private final InterviewQuestionMapper interviewQuestionMapper;
    private final ReferenceAnswerMapper referenceAnswerMapper;
    private final ObjectMapper objectMapper;

    public QuestionGenerationServiceImpl(
            MaterialParseService materialParseService,
            ResumeQuestionFocusExtractor resumeQuestionFocusExtractor,
            PromptTemplateService promptTemplateService,
            LlmClient llmClient,
            InterviewQuestionMapper interviewQuestionMapper,
            ReferenceAnswerMapper referenceAnswerMapper,
            ObjectMapper objectMapper
    ) {
        this.materialParseService = materialParseService;
        this.resumeQuestionFocusExtractor = resumeQuestionFocusExtractor;
        this.promptTemplateService = promptTemplateService;
        this.llmClient = llmClient;
        this.interviewQuestionMapper = interviewQuestionMapper;
        this.referenceAnswerMapper = referenceAnswerMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public List<QuestionSummaryResponse> generateQuestions(String taskId, QuestionGenerateRequest request) {
        TaskParseResultResponse parseResult = materialParseService.getParseResult(taskId);
        int count = request == null ? 3 : request.normalizedCount();
        List<InterviewQuestion> existingQuestions = loadExistingQuestions(taskId);
        String materialContext = buildMaterialContext(parseResult);
        String resumeOutline = resumeQuestionFocusExtractor.extractForPrompt(parseResult.resume().rawText());
        String userPrompt = buildQuestionPrompt(count, materialContext, resumeOutline, existingQuestions);
        String systemPrompt = promptTemplateService.load(QUESTION_PROMPT);
        GeneratedQuestionSet generated = generateStructuredQuestions(systemPrompt, userPrompt, count, materialContext, resumeOutline, existingQuestions);

        List<InterviewQuestion> saved = new ArrayList<>();
        Instant now = Instant.now();
        int nextSourceOrder = existingQuestions.stream()
                .map(InterviewQuestion::getSourceOrder)
                .filter(order -> order != null)
                .max(Integer::compareTo)
                .orElse(0) + 1;
        List<String> existingFingerprints = new ArrayList<>(existingQuestions.stream()
                .map(this::questionFingerprint)
                .toList());
        for (GeneratedQuestionItem item : generated.questions()) {
            validateQuestion(item);
            String fingerprint = questionFingerprint(item.title(), item.questionText());
            if (existingFingerprints.contains(fingerprint)) {
                continue;
            }
            InterviewQuestion question = new InterviewQuestion();
            question.setId(UUID.randomUUID().toString());
            question.setTaskId(taskId);
            question.setTitle(item.title().trim());
            question.setQuestionText(item.questionText().trim());
            question.setQuestionType(normalize(item.questionType(), "PROJECT"));
            question.setDifficulty(normalize(item.difficulty(), "MEDIUM"));
            question.setSourceBasis(normalize(item.sourceBasis(), "RESUME"));
            question.setCompetencyPointsJson(writeJson(nonNullList(item.competencyPoints())));
            question.setFollowUpDirectionsJson(writeJson(nonNullList(item.followUpDirections())));
            question.setPriority(normalize(item.priority(), "P1"));
            question.setStatus("READY");
            question.setSourceOrder(nextSourceOrder);
            question.setCreatedAt(now);
            interviewQuestionMapper.insert(question);
            saved.add(question);
            existingFingerprints.add(fingerprint);
            nextSourceOrder++;
        }
        if (saved.isEmpty()) {
            throw BusinessException.badRequest("模型生成的题目均与已有题库重复，请继续重试或调整材料");
        }
        return listQuestions(taskId, null, null, null);
    }

    @Override
    public List<QuestionSummaryResponse> listQuestions(String taskId, String questionType, String difficulty, String sourceBasis) {
        LambdaQueryWrapper<InterviewQuestion> wrapper = new LambdaQueryWrapper<InterviewQuestion>()
                .eq(InterviewQuestion::getTaskId, taskId)
                .orderByAsc(InterviewQuestion::getSourceOrder)
                .orderByAsc(InterviewQuestion::getCreatedAt);
        if (StringUtils.hasText(questionType)) {
            wrapper.eq(InterviewQuestion::getQuestionType, questionType.trim());
        }
        if (StringUtils.hasText(difficulty)) {
            wrapper.eq(InterviewQuestion::getDifficulty, difficulty.trim());
        }
        if (StringUtils.hasText(sourceBasis)) {
            wrapper.eq(InterviewQuestion::getSourceBasis, sourceBasis.trim());
        }
        return interviewQuestionMapper.selectList(wrapper).stream()
                .map(question -> QuestionSummaryResponse.from(question, objectMapper))
                .toList();
    }

    @Override
    public QuestionDetailResponse getQuestion(String questionId) {
        InterviewQuestion question = interviewQuestionMapper.selectById(questionId);
        if (question == null) {
            throw BusinessException.notFound("Question not found");
        }
        ReferenceAnswer answer = referenceAnswerMapper.selectOne(new LambdaQueryWrapper<ReferenceAnswer>()
                .eq(ReferenceAnswer::getQuestionId, questionId)
                .orderByDesc(ReferenceAnswer::getUpdatedAt)
                .last("limit 1"));
        return new QuestionDetailResponse(
                QuestionSummaryResponse.from(question, objectMapper),
                com.interviewlens.dto.response.ReferenceAnswerResponse.from(answer)
        );
    }

    private List<InterviewQuestion> loadExistingQuestions(String taskId) {
        return interviewQuestionMapper.selectList(new LambdaQueryWrapper<InterviewQuestion>()
                .eq(InterviewQuestion::getTaskId, taskId)
                .orderByAsc(InterviewQuestion::getSourceOrder)
                .orderByAsc(InterviewQuestion::getCreatedAt));
    }

    private String buildQuestionPrompt(
            int count,
            String materialContext,
            String resumeOutline,
            List<InterviewQuestion> existingQuestions
    ) {
        return """
                # 生成数量
                %d

                # 生成模式
                这是小批次追加生成。请只生成新的题目，不要覆盖、改写或重复已有题目。
                如果已有题库不为空，请沿着简历顺序从后续经历、项目、技能或 JD 匹配点继续推进。

                # 已有题库
                %s

                # 候选人材料
                %s

                # 简历面试关注大纲（专业技能优先）
                %s

                请生成结构化题库 JSON。JSON 根对象必须包含 questions 数组。
                """.formatted(
                count,
                buildExistingQuestionContext(existingQuestions),
                materialContext,
                resumeOutline
        );
    }

    private GeneratedQuestionSet generateStructuredQuestions(
            String systemPrompt,
            String userPrompt,
            int count,
            String materialContext,
            String resumeOutline,
            List<InterviewQuestion> existingQuestions
    ) {
        String content = llmClient.generateJson(systemPrompt, userPrompt);
        try {
            return readGeneratedQuestions(systemPrompt, userPrompt, content);
        } catch (BusinessException exception) {
            if (count <= 1) {
                throw exception;
            }
            String singleQuestionPrompt = buildQuestionPrompt(1, materialContext, resumeOutline, existingQuestions)
                    + "\n上一轮小批次生成失败。请降低复杂度，这次只生成 1 道新题，并严格输出合法 JSON。";
            String singleQuestionContent = llmClient.generateJson(systemPrompt, singleQuestionPrompt);
            return readGeneratedQuestions(systemPrompt, singleQuestionPrompt, singleQuestionContent);
        }
    }

    private String buildMaterialContext(TaskParseResultResponse parseResult) {
        StringBuilder builder = new StringBuilder();
        builder.append("任务ID: ").append(parseResult.taskId()).append('\n');
        builder.append("简历出题关注内容（专业技能优先，已排除教育经历、获奖证书、校园经历、个人信息等低相关内容）:\n")
                .append(resumeQuestionFocusExtractor.extractForPrompt(parseResult.resume().rawText()))
                .append("\n\n");
        if (parseResult.jd() != null && StringUtils.hasText(parseResult.jd().rawText())) {
            builder.append("目标岗位 JD:\n")
                    .append(limit(parseResult.jd().rawText(), MAX_JD_CONTEXT_CHARS))
                    .append("\n\n");
        }
        builder.append("源码包摘要:\n");
        if (parseResult.sourcePackages().isEmpty()) {
            builder.append("暂无源码包摘要。\n");
        }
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

    private String buildExistingQuestionContext(List<InterviewQuestion> existingQuestions) {
        if (existingQuestions.isEmpty()) {
            return "暂无已有题目。这是第一批题库。";
        }
        StringBuilder builder = new StringBuilder();
        for (InterviewQuestion question : existingQuestions) {
            builder.append("- [")
                    .append(question.getSourceOrder())
                    .append("] ")
                    .append(question.getTitle())
                    .append(" | ")
                    .append(question.getQuestionType())
                    .append(" | ")
                    .append(question.getSourceBasis())
                    .append('\n');
            builder.append("  ")
                    .append(limit(question.getQuestionText(), 180))
                    .append('\n');
            if (builder.length() >= MAX_EXISTING_QUESTION_CONTEXT_CHARS) {
                builder.append("[已有题目较多，后续已截断]");
                break;
            }
        }
        return builder.toString();
    }

    private GeneratedQuestionSet readGeneratedQuestions(String systemPrompt, String originalUserPrompt, String content) {
        try {
            return parseAndValidateGeneratedQuestions(content);
        } catch (BusinessException firstFailure) {
            String retryPrompt = """
                    上一轮输出不是合法题库 JSON，无法入库。

                    # 上一轮输出
                    %s

                    # 原始任务
                    %s

                    请重新输出合法 JSON。只输出 JSON 对象，不要 Markdown、不要代码块、不要解释。
                    JSON 根对象必须包含 questions 数组，每个题目必须包含 title、questionText、questionType、difficulty、sourceBasis、competencyPoints、followUpDirections、priority、sourceOrder。
                    """.formatted(limit(content, 3000), originalUserPrompt);
            String retryContent = llmClient.generateJson(systemPrompt, retryPrompt);
            try {
                return parseAndValidateGeneratedQuestions(retryContent);
            } catch (BusinessException secondFailure) {
                throw BusinessException.badRequest("模型未返回可解析的题库 JSON，请重试或减少生成数量");
            }
        }
    }

    private GeneratedQuestionSet parseAndValidateGeneratedQuestions(String content) {
        GeneratedQuestionSet generated = readJson(content, GeneratedQuestionSet.class);
        if (generated.questions() == null || generated.questions().isEmpty()) {
            throw BusinessException.badRequest("Question generation returned no questions");
        }
        generated.questions().forEach(QuestionGenerationServiceImpl::validateQuestion);
        return generated;
    }

    private <T> T readJson(String content, Class<T> type) {
        try {
            return objectMapper.readValue(extractJson(content), type);
        } catch (JsonProcessingException exception) {
            throw BusinessException.badRequest("Could not parse generated structured output");
        }
    }

    private String writeJson(List<String> values) {
        try {
            return objectMapper.writeValueAsString(values);
        } catch (JsonProcessingException exception) {
            throw BusinessException.badRequest("Could not store generated question");
        }
    }

    private static void validateQuestion(GeneratedQuestionItem item) {
        if (item == null || !StringUtils.hasText(item.title()) || !StringUtils.hasText(item.questionText())) {
            throw BusinessException.badRequest("Generated question is missing required fields");
        }
    }

    private static List<String> nonNullList(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return values.stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .toList();
    }

    private String questionFingerprint(InterviewQuestion question) {
        return questionFingerprint(question.getTitle(), question.getQuestionText());
    }

    private String questionFingerprint(String title, String questionText) {
        return (normalize(title, "") + "|" + normalize(questionText, ""))
                .replaceAll("\\s+", "")
                .toLowerCase();
    }

    private static String normalize(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim() : fallback;
    }

    private static String extractJson(String content) {
        if (content == null) {
            throw BusinessException.badRequest("Generated content is empty");
        }
        String trimmed = content.trim();
        if (trimmed.startsWith("```")) {
            int firstLineEnd = trimmed.indexOf('\n');
            int lastFence = trimmed.lastIndexOf("```");
            if (firstLineEnd >= 0 && lastFence > firstLineEnd) {
                trimmed = trimmed.substring(firstLineEnd + 1, lastFence).trim();
            }
        }
        int objectStart = trimmed.indexOf('{');
        int objectEnd = trimmed.lastIndexOf('}');
        if (objectStart < 0 || objectEnd < objectStart) {
            throw BusinessException.badRequest("Generated content does not contain JSON");
        }
        return trimmed.substring(objectStart, objectEnd + 1);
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
