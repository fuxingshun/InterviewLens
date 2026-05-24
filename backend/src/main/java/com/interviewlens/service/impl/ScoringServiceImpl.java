package com.interviewlens.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interviewlens.common.error.BusinessException;
import com.interviewlens.dto.llm.GeneratedAnswerScore;
import com.interviewlens.dto.llm.GeneratedHighRiskQuestion;
import com.interviewlens.dto.llm.GeneratedScoreDimension;
import com.interviewlens.dto.llm.GeneratedSessionScore;
import com.interviewlens.dto.response.SourcePackageParseResponse;
import com.interviewlens.dto.response.TaskParseResultResponse;
import com.interviewlens.entity.AnswerRecord;
import com.interviewlens.entity.MockSession;
import com.interviewlens.llm.LlmClient;
import com.interviewlens.service.PromptTemplateService;
import com.interviewlens.service.ScoringService;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class ScoringServiceImpl implements ScoringService {

    private static final String SCORE_PROMPT = "interview-score-system.md";
    private static final int MAX_RESUME_CONTEXT_CHARS = 5000;
    private static final int MAX_JD_CONTEXT_CHARS = 2500;
    private static final List<String> SCORE_DIMENSION_KEYS = List.of(
            "completeness",
            "technical_accuracy",
            "project_consistency",
            "communication_structure",
            "business_understanding",
            "depth",
            "jd_match"
    );

    private final PromptTemplateService promptTemplateService;
    private final LlmClient llmClient;
    private final ObjectMapper objectMapper;

    public ScoringServiceImpl(
            PromptTemplateService promptTemplateService,
            LlmClient llmClient,
            ObjectMapper objectMapper
    ) {
        this.promptTemplateService = promptTemplateService;
        this.llmClient = llmClient;
        this.objectMapper = objectMapper;
    }

    @Override
    public GeneratedSessionScore scoreSession(
            MockSession session,
            TaskParseResultResponse parseResult,
            List<AnswerRecord> answeredRecords
    ) {
        String systemPrompt = promptTemplateService.load(SCORE_PROMPT);
        String userPrompt = buildUserPrompt(session, parseResult, answeredRecords);
        String content = llmClient.generateJson(systemPrompt, userPrompt);
        return readSessionScore(systemPrompt, userPrompt, content, answeredRecords);
    }

    private String buildUserPrompt(
            MockSession session,
            TaskParseResultResponse parseResult,
            List<AnswerRecord> answeredRecords
    ) {
        StringBuilder rounds = new StringBuilder();
        for (int index = 0; index < answeredRecords.size(); index++) {
            AnswerRecord record = answeredRecords.get(index);
            rounds.append("## Round ").append(index + 1).append('\n');
            rounds.append("recordId: ").append(record.getId()).append('\n');
            rounds.append("面试官问题: ").append(limit(record.getQuestionText(), 1200)).append('\n');
            rounds.append("候选人回答: ").append(limit(record.getUserAnswer(), 1800)).append('\n');
            if (StringUtils.hasText(record.getAiFollowUp())) {
                rounds.append("AI 追问/下一问: ").append(limit(record.getAiFollowUp(), 1200)).append('\n');
            }
            rounds.append('\n');
        }

        return """
                # 会话
                sessionId: %s
                taskId: %s

                # 候选人材料
                %s

                # 作答记录
                %s

                请对每一轮作答和整场会话输出结构化评分 JSON。
                """.formatted(session.getId(), session.getTaskId(), buildMaterialContext(parseResult), rounds);
    }

    private String buildMaterialContext(TaskParseResultResponse parseResult) {
        StringBuilder builder = new StringBuilder();
        builder.append("简历文本:\n")
                .append(limit(parseResult.resume().rawText(), MAX_RESUME_CONTEXT_CHARS))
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
            builder.append("  关键文件: ").append(String.join(", ", sourcePackage.directoryEntries())).append('\n');
            if (!sourcePackage.riskItems().isEmpty()) {
                builder.append("  风险提示: ").append(String.join(", ", sourcePackage.riskItems())).append('\n');
            }
        }
        return builder.toString();
    }

    private GeneratedSessionScore readSessionScore(
            String systemPrompt,
            String originalUserPrompt,
            String content,
            List<AnswerRecord> answeredRecords
    ) {
        try {
            return parseAndValidate(content, answeredRecords);
        } catch (BusinessException firstFailure) {
            String retryPrompt = """
                    上一轮输出不是合法评分 JSON，无法入库。

                    # 上一轮输出
                    %s

                    # 原始任务
                    %s

                    请重新输出合法 JSON。只输出 JSON 对象，不要 Markdown、不要代码块、不要解释。
                    JSON 根对象必须包含 overallScore、dimensionScores、answerScores、highRiskQuestions。
                    answerScores 必须覆盖每一个 recordId。
                    """.formatted(limit(content, 3000), originalUserPrompt);
            String retryContent = llmClient.generateJson(systemPrompt, retryPrompt);
            try {
                return parseAndValidate(retryContent, answeredRecords);
            } catch (BusinessException secondFailure) {
                return fallbackScore(answeredRecords);
            }
        }
    }

    private GeneratedSessionScore parseAndValidate(String content, List<AnswerRecord> answeredRecords) {
        GeneratedSessionScore score = readJson(content, GeneratedSessionScore.class);
        if (score.overallScore() == null || score.answerScores() == null || score.answerScores().isEmpty()) {
            throw BusinessException.badRequest("Scoring result is missing required fields");
        }
        validateScoreRange(score.overallScore());
        Set<String> expectedRecordIds = answeredRecords.stream()
                .map(AnswerRecord::getId)
                .collect(Collectors.toSet());
        Set<String> actualRecordIds = score.answerScores().stream()
                .map(GeneratedAnswerScore::recordId)
                .filter(StringUtils::hasText)
                .collect(Collectors.toSet());
        if (!actualRecordIds.containsAll(expectedRecordIds)) {
            throw BusinessException.badRequest("Scoring result does not cover all answer records");
        }
        for (GeneratedAnswerScore answerScore : score.answerScores()) {
            if (!expectedRecordIds.contains(answerScore.recordId())) {
                continue;
            }
            if (answerScore.scoreTotal() == null || answerScore.dimensions() == null || answerScore.dimensions().isEmpty()) {
                throw BusinessException.badRequest("Answer scoring result is missing required fields");
            }
            validateScoreRange(answerScore.scoreTotal());
            validateDimensions(answerScore.dimensions());
        }
        validateDimensions(score.dimensionScores());
        return score;
    }

    private static void validateDimensions(List<GeneratedScoreDimension> dimensions) {
        if (dimensions == null || dimensions.isEmpty()) {
            throw BusinessException.badRequest("Scoring dimensions are missing");
        }
        Map<String, GeneratedScoreDimension> byKey = dimensions.stream()
                .filter(dimension -> dimension != null && StringUtils.hasText(dimension.key()))
                .collect(Collectors.toMap(GeneratedScoreDimension::key, dimension -> dimension, (first, second) -> first));
        for (String key : SCORE_DIMENSION_KEYS) {
            GeneratedScoreDimension dimension = byKey.get(key);
            if (dimension == null || dimension.score() == null || !StringUtils.hasText(dimension.reason())) {
                throw BusinessException.badRequest("Scoring dimensions are incomplete");
            }
            validateScoreRange(dimension.score());
        }
    }

    private <T> T readJson(String content, Class<T> type) {
        String cleaned = cleanGeneratedText(content);
        try {
            return objectMapper.readValue(extractJson(cleaned), type);
        } catch (JsonProcessingException | BusinessException firstException) {
            try {
                String unwrapped = objectMapper.readValue(cleaned, String.class);
                return objectMapper.readValue(extractJson(unwrapped), type);
            } catch (JsonProcessingException | BusinessException secondException) {
                throw BusinessException.badRequest("Could not parse generated structured score");
            }
        }
    }

    private static GeneratedSessionScore fallbackScore(List<AnswerRecord> answeredRecords) {
        List<GeneratedAnswerScore> answerScores = answeredRecords.stream()
                .map(record -> {
                    int score = heuristicScore(record.getUserAnswer());
                    return new GeneratedAnswerScore(
                            record.getId(),
                            score,
                            dimensions(score),
                            fallbackAdvice(score),
                            fallbackBetterAnswer(record)
                    );
                })
                .toList();
        int overallScore = (int) Math.round(answerScores.stream()
                .mapToInt(GeneratedAnswerScore::scoreTotal)
                .average()
                .orElse(0));
        List<GeneratedHighRiskQuestion> highRiskQuestions = answerScores.stream()
                .filter(answerScore -> answerScore.scoreTotal() < 70)
                .map(answerScore -> {
                    AnswerRecord record = answeredRecords.stream()
                            .filter(item -> item.getId().equals(answerScore.recordId()))
                            .findFirst()
                            .orElse(null);
                    return new GeneratedHighRiskQuestion(
                            answerScore.recordId(),
                            record == null ? "" : limit(record.getQuestionText(), 300),
                            answerScore.scoreTotal(),
                            "模型评分输出无法解析，系统根据回答长度和结构完整度给出保守风险标记。"
                    );
                })
                .toList();
        return new GeneratedSessionScore(
                overallScore,
                dimensions(overallScore),
                answerScores,
                highRiskQuestions
        );
    }

    private static int heuristicScore(String answer) {
        if (!StringUtils.hasText(answer)) {
            return 0;
        }
        int length = answer.trim().length();
        int score;
        if (length < 20) {
            score = 45;
        } else if (length < 80) {
            score = 60;
        } else if (length < 180) {
            score = 72;
        } else {
            score = 80;
        }
        if (answer.contains("因为") || answer.contains("所以") || answer.contains("首先") || answer.contains("然后")) {
            score += 4;
        }
        if (answer.contains("项目") || answer.contains("负责") || answer.contains("实现")) {
            score += 4;
        }
        return Math.min(score, 88);
    }

    private static List<GeneratedScoreDimension> dimensions(int score) {
        return List.of(
                new GeneratedScoreDimension("completeness", "完整度", score, fallbackReason(score, "回答覆盖程度")),
                new GeneratedScoreDimension("technical_accuracy", "技术准确性", score, fallbackReason(score, "技术表述")),
                new GeneratedScoreDimension("project_consistency", "项目一致性", score, fallbackReason(score, "项目经历关联")),
                new GeneratedScoreDimension("communication_structure", "表达结构", score, fallbackReason(score, "表达层次")),
                new GeneratedScoreDimension("business_understanding", "业务理解", score, fallbackReason(score, "业务目标说明")),
                new GeneratedScoreDimension("depth", "深度", score, fallbackReason(score, "机制和边界展开")),
                new GeneratedScoreDimension("jd_match", "JD 匹配度", score, "未能解析模型维度评分时，按通用岗位要求和本轮回答完整度保守评估。")
        );
    }

    private static String fallbackReason(int score, String topic) {
        if (score >= 80) {
            return topic + "较完整，但仍建议补充量化结果和关键取舍。";
        }
        if (score >= 70) {
            return topic + "基本可用，但需要补充更具体的项目证据。";
        }
        return topic + "不足，回答偏短或缺少可验证细节。";
    }

    private static String fallbackAdvice(int score) {
        if (score >= 75) {
            return "建议继续补充背景、关键技术方案、个人职责、结果指标和复盘改进，让回答更像真实项目经历。";
        }
        return "建议按“背景 -> 个人职责 -> 技术方案 -> 难点取舍 -> 结果复盘”的顺序重写回答，避免只给一句结论。";
    }

    private static String fallbackBetterAnswer(AnswerRecord record) {
        return """
                我会先说明这个问题对应的项目背景和我负责的部分，再展开关键方案。针对“%s”，我需要补充具体实现、异常路径、技术取舍和结果指标。当前回答可以作为方向，但正式面试时应结合简历或源码中的真实模块，把自己的职责和最终效果讲清楚。
                """.formatted(limit(record.getQuestionText(), 300)).trim();
    }

    private static void validateScoreRange(int score) {
        if (score < 0 || score > 100) {
            throw BusinessException.badRequest("Score must be between 0 and 100");
        }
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
        return cleaned.trim();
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
