package com.interviewlens.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interviewlens.common.error.BusinessException;
import com.interviewlens.common.util.ReferenceAnswerTextSanitizer;
import com.interviewlens.dto.llm.GeneratedReferenceAnswer;
import com.interviewlens.dto.response.ReferenceAnswerResponse;
import com.interviewlens.dto.response.SourcePackageParseResponse;
import com.interviewlens.dto.response.TaskParseResultResponse;
import com.interviewlens.entity.InterviewQuestion;
import com.interviewlens.entity.ReferenceAnswer;
import com.interviewlens.llm.LlmClient;
import com.interviewlens.mapper.InterviewQuestionMapper;
import com.interviewlens.mapper.ReferenceAnswerMapper;
import com.interviewlens.parser.ResumeQuestionFocusExtractor;
import com.interviewlens.service.AnswerGenerationService;
import com.interviewlens.service.MaterialParseService;
import com.interviewlens.service.PromptTemplateService;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class AnswerGenerationServiceImpl implements AnswerGenerationService {

    private static final String ANSWER_PROMPT = "answer-generate-system.md";

    private final MaterialParseService materialParseService;
    private final ResumeQuestionFocusExtractor resumeQuestionFocusExtractor;
    private final PromptTemplateService promptTemplateService;
    private final LlmClient llmClient;
    private final InterviewQuestionMapper interviewQuestionMapper;
    private final ReferenceAnswerMapper referenceAnswerMapper;
    private final ObjectMapper objectMapper;

    public AnswerGenerationServiceImpl(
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
    public ReferenceAnswerResponse generateAnswer(String questionId) {
        InterviewQuestion question = interviewQuestionMapper.selectById(questionId);
        if (question == null) {
            throw BusinessException.notFound("Question not found");
        }
        TaskParseResultResponse parseResult = materialParseService.getParseResult(question.getTaskId());
        String userPrompt = """
                # 面试题
                标题：%s
                正文：%s
                题型：%s
                难度：%s
                来源：%s
                考察点：%s
                追问方向：%s

                # 候选人材料
                %s

                请生成结构化参考答案 JSON。
                """.formatted(
                question.getTitle(),
                question.getQuestionText(),
                question.getQuestionType(),
                question.getDifficulty(),
                question.getSourceBasis(),
                question.getCompetencyPointsJson(),
                question.getFollowUpDirectionsJson(),
                buildMaterialContext(parseResult)
        );
        String systemPrompt = promptTemplateService.load(ANSWER_PROMPT);
        String content = llmClient.generateJson(systemPrompt, userPrompt);
        GeneratedReferenceAnswer generated = readGeneratedAnswer(systemPrompt, userPrompt, content, question);

        ReferenceAnswer answer = referenceAnswerMapper.selectOne(new LambdaQueryWrapper<ReferenceAnswer>()
                .eq(ReferenceAnswer::getQuestionId, questionId)
                .last("limit 1"));
        Instant now = Instant.now();
        boolean isNew = answer == null;
        if (answer == null) {
            answer = new ReferenceAnswer();
            answer.setId(UUID.randomUUID().toString());
            answer.setQuestionId(questionId);
            answer.setCreatedAt(now);
        }
        answer.setAnswerType(normalize(generated.answerType(), "MIXED"));
        answer.setDirectAnswer(limitAnswerText(ReferenceAnswerTextSanitizer.directAnswer(generated.directAnswer()), 1200));
        answer.setDetailAnswer(limitAnswerText(ReferenceAnswerTextSanitizer.detailAnswer(normalize(generated.detailAnswer(), "")), 3000));
        answer.setProjectRelation(limitAnswerText(ReferenceAnswerTextSanitizer.projectRelation(normalize(generated.projectRelation(), "")), 1200));
        answer.setCaveats(limitAnswerText(ReferenceAnswerTextSanitizer.caveats(normalize(generated.caveats(), "")), 1200));
        answer.setUpdatedAt(now);
        if (isNew) {
            referenceAnswerMapper.insert(answer);
        } else {
            referenceAnswerMapper.updateById(answer);
        }
        return ReferenceAnswerResponse.from(answer);
    }

    private String buildMaterialContext(TaskParseResultResponse parseResult) {
        StringBuilder builder = new StringBuilder();
        builder.append("简历作答关注内容（专业技能优先，已排除教育经历、获奖证书、校园经历、个人信息等低相关内容）:\n")
                .append(resumeQuestionFocusExtractor.extractForPrompt(parseResult.resume().rawText()))
                .append("\n\n");
        if (parseResult.jd() != null && StringUtils.hasText(parseResult.jd().rawText())) {
            builder.append("目标岗位 JD:\n").append(limit(parseResult.jd().rawText(), 2500)).append("\n\n");
        }
        builder.append("源码包摘要:\n");
        if (parseResult.sourcePackages().isEmpty()) {
            builder.append("暂无源码包摘要。\n");
        }
        for (SourcePackageParseResponse sourcePackage : parseResult.sourcePackages()) {
            builder.append("- 项目名: ").append(sourcePackage.projectName()).append('\n');
            builder.append("  关键文件: ").append(String.join(", ", sourcePackage.directoryEntries())).append('\n');
            if (!sourcePackage.riskItems().isEmpty()) {
                builder.append("  风险提示: ").append(String.join(", ", sourcePackage.riskItems())).append('\n');
            }
        }
        return builder.toString();
    }

    private GeneratedReferenceAnswer readGeneratedAnswer(
            String systemPrompt,
            String originalUserPrompt,
            String content,
            InterviewQuestion question
    ) {
        try {
            return parseAndValidateAnswer(content);
        } catch (BusinessException firstFailure) {
            String retryPrompt = """
                    上一轮输出不是合法参考答案 JSON，无法入库。

                    # 上一轮输出
                    %s

                    # 原始任务
                    %s

                    请重新输出合法 JSON。只输出 JSON 对象，不要 Markdown、不要代码块、不要解释。
                    JSON 根对象必须包含 answerType、directAnswer、detailAnswer、projectRelation、caveats。
                    """.formatted(limit(content, 3000), originalUserPrompt);
            String retryContent = llmClient.generateJson(systemPrompt, retryPrompt);
            try {
                return parseAndValidateAnswer(retryContent);
            } catch (BusinessException secondFailure) {
                return fallbackAnswer(question, retryContent, content);
            }
        }
    }

    private GeneratedReferenceAnswer parseAndValidateAnswer(String content) {
        GeneratedReferenceAnswer answer = readJson(content, GeneratedReferenceAnswer.class);
        validateAnswer(answer);
        return answer;
    }

    private GeneratedReferenceAnswer readJson(String content, Class<GeneratedReferenceAnswer> type) {
        String cleaned = cleanGeneratedText(content);
        try {
            return objectMapper.readValue(extractJson(cleaned), type);
        } catch (JsonProcessingException | BusinessException firstException) {
            try {
                String unwrapped = objectMapper.readValue(cleaned, String.class);
                return objectMapper.readValue(extractJson(unwrapped), type);
            } catch (JsonProcessingException | BusinessException secondException) {
                throw BusinessException.badRequest("Could not parse generated structured answer");
            }
        }
    }

    private static void validateAnswer(GeneratedReferenceAnswer answer) {
        if (answer == null || !StringUtils.hasText(ReferenceAnswerTextSanitizer.directAnswer(answer.directAnswer()))) {
            throw BusinessException.badRequest("Could not parse generated structured answer");
        }
    }

    private static GeneratedReferenceAnswer fallbackAnswer(
            InterviewQuestion question,
            String retryContent,
            String firstContent
    ) {
        String rawText = firstNonBlank(cleanGeneratedText(retryContent), cleanGeneratedText(firstContent));
        if (!StringUtils.hasText(rawText)) {
            rawText = """
                    我会先围绕“%s”给出结论，再结合简历或项目材料说明自己的实际做法。回答时重点补充背景、方案、关键取舍和结果，避免只停留在概念解释。
                    """.formatted(question.getTitle());
        }
        String directAnswer = limitAnswerText(ReferenceAnswerTextSanitizer.directAnswer(rawText), 1200);
        String detailAnswer = limitAnswerText(ReferenceAnswerTextSanitizer.detailAnswer(rawText), 3000);
        if (!StringUtils.hasText(directAnswer)) {
            directAnswer = limitAnswerText(rawText, 1200);
        }
        if (!StringUtils.hasText(detailAnswer)) {
            detailAnswer = directAnswer;
        }
        return new GeneratedReferenceAnswer(
                "MIXED",
                directAnswer,
                detailAnswer,
                "该答案来自模型非结构化输出的兜底整理，请结合候选人材料进一步校准项目细节。",
                "模型未返回标准 JSON，系统已保留可用文本作为参考答案；正式使用前建议人工复核。"
        );
    }

    private static String cleanGeneratedText(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        String cleaned = value.trim();
        if (cleaned.startsWith("```")) {
            int firstLineEnd = cleaned.indexOf('\n');
            int lastFence = cleaned.lastIndexOf("```");
            if (firstLineEnd >= 0 && lastFence > firstLineEnd) {
                cleaned = cleaned.substring(firstLineEnd + 1, lastFence).trim();
            }
        }
        return cleaned
                .replaceFirst("^参考答案[:：]\\s*", "")
                .replaceFirst("^答案[:：]\\s*", "")
                .trim();
    }

    private static String firstNonBlank(String first, String second) {
        return StringUtils.hasText(first) ? first : second;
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

    private static String limitAnswerText(String value, int maxChars) {
        if (value == null) {
            return "";
        }
        if (value.length() <= maxChars) {
            return value;
        }
        return value.substring(0, maxChars).trim();
    }
}
