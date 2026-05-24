package com.interviewlens.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interviewlens.common.error.BusinessException;
import com.interviewlens.dto.llm.GeneratedAnswerScore;
import com.interviewlens.dto.llm.GeneratedReportContent;
import com.interviewlens.dto.llm.GeneratedSessionScore;
import com.interviewlens.dto.response.InterviewReportResponse;
import com.interviewlens.dto.response.TaskParseResultResponse;
import com.interviewlens.entity.AnswerRecord;
import com.interviewlens.entity.InterviewReport;
import com.interviewlens.entity.MockSession;
import com.interviewlens.llm.LlmClient;
import com.interviewlens.mapper.AnswerRecordMapper;
import com.interviewlens.mapper.InterviewReportMapper;
import com.interviewlens.mapper.MockSessionMapper;
import com.interviewlens.service.MaterialParseService;
import com.interviewlens.service.PromptTemplateService;
import com.interviewlens.service.ReportService;
import com.interviewlens.service.ScoringService;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class ReportServiceImpl implements ReportService {

    private static final String STATUS_COMPLETED = "COMPLETED";
    private static final String REPORT_PROMPT = "report-generate-system.md";

    private final MockSessionMapper mockSessionMapper;
    private final AnswerRecordMapper answerRecordMapper;
    private final InterviewReportMapper interviewReportMapper;
    private final MaterialParseService materialParseService;
    private final ScoringService scoringService;
    private final PromptTemplateService promptTemplateService;
    private final LlmClient llmClient;
    private final ObjectMapper objectMapper;

    public ReportServiceImpl(
            MockSessionMapper mockSessionMapper,
            AnswerRecordMapper answerRecordMapper,
            InterviewReportMapper interviewReportMapper,
            MaterialParseService materialParseService,
            ScoringService scoringService,
            PromptTemplateService promptTemplateService,
            LlmClient llmClient,
            ObjectMapper objectMapper
    ) {
        this.mockSessionMapper = mockSessionMapper;
        this.answerRecordMapper = answerRecordMapper;
        this.interviewReportMapper = interviewReportMapper;
        this.materialParseService = materialParseService;
        this.scoringService = scoringService;
        this.promptTemplateService = promptTemplateService;
        this.llmClient = llmClient;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public InterviewReportResponse generateReport(String sessionId) {
        MockSession session = loadSession(sessionId);
        if (!STATUS_COMPLETED.equals(session.getStatus())) {
            throw BusinessException.badRequest("请先结束面试，再生成报告");
        }
        List<AnswerRecord> answeredRecords = loadAnsweredRecords(sessionId);
        if (answeredRecords.isEmpty()) {
            throw BusinessException.badRequest("没有可评分的面试回答");
        }

        TaskParseResultResponse parseResult = materialParseService.getParseResult(session.getTaskId());
        GeneratedSessionScore score = scoringService.scoreSession(session, parseResult, answeredRecords);
        persistAnswerScores(answeredRecords, score);

        List<AnswerRecord> scoredRecords = loadRecords(sessionId);
        GeneratedReportContent reportContent = generateReportContent(session, scoredRecords, score);
        InterviewReport report = upsertReport(session, score, reportContent);
        return InterviewReportResponse.from(report, scoredRecords, objectMapper);
    }

    @Override
    public InterviewReportResponse getReport(String sessionId) {
        InterviewReport report = interviewReportMapper.selectOne(new LambdaQueryWrapper<InterviewReport>()
                .eq(InterviewReport::getSessionId, sessionId)
                .orderByDesc(InterviewReport::getCreatedAt)
                .last("limit 1"));
        if (report == null) {
            throw BusinessException.notFound("Report not found");
        }
        return InterviewReportResponse.from(report, loadRecords(sessionId), objectMapper);
    }

    @Override
    public Optional<InterviewReport> findLatestReportByTaskId(String taskId) {
        InterviewReport report = interviewReportMapper.selectOne(new LambdaQueryWrapper<InterviewReport>()
                .eq(InterviewReport::getTaskId, taskId)
                .orderByDesc(InterviewReport::getCreatedAt)
                .last("limit 1"));
        return Optional.ofNullable(report);
    }

    private void persistAnswerScores(List<AnswerRecord> records, GeneratedSessionScore score) {
        Map<String, GeneratedAnswerScore> scoresByRecordId = score.answerScores().stream()
                .filter(answerScore -> StringUtils.hasText(answerScore.recordId()))
                .collect(Collectors.toMap(GeneratedAnswerScore::recordId, answerScore -> answerScore, (first, second) -> first));
        for (AnswerRecord record : records) {
            GeneratedAnswerScore answerScore = scoresByRecordId.get(record.getId());
            if (answerScore == null) {
                continue;
            }
            record.setScoreTotal(answerScore.scoreTotal());
            record.setScoreJson(writeJson(answerScore.dimensions()));
            record.setImprovementAdvice(limit(answerScore.improvementAdvice(), 3000));
            record.setBetterAnswer(limit(answerScore.betterAnswer(), 5000));
            answerRecordMapper.updateById(record);
        }
    }

    private GeneratedReportContent generateReportContent(
            MockSession session,
            List<AnswerRecord> records,
            GeneratedSessionScore score
    ) {
        String userPrompt = """
                # 会话
                sessionId: %s
                taskId: %s
                overallScore: %d

                # 维度评分
                %s

                # 高风险问题
                %s

                # 逐轮记录
                %s

                请生成面试复盘报告 JSON。
                """.formatted(
                session.getId(),
                session.getTaskId(),
                score.overallScore(),
                writeJson(score.dimensionScores()),
                writeJson(score.highRiskQuestions()),
                buildRecordSummary(records)
        );
        String systemPrompt = promptTemplateService.load(REPORT_PROMPT);
        String content = llmClient.generateJson(systemPrompt, userPrompt);
        try {
            return readReportContent(systemPrompt, userPrompt, content);
        } catch (BusinessException exception) {
            return fallbackReportContent(records, score);
        }
    }

    private InterviewReport upsertReport(
            MockSession session,
            GeneratedSessionScore score,
            GeneratedReportContent content
    ) {
        InterviewReport report = interviewReportMapper.selectOne(new LambdaQueryWrapper<InterviewReport>()
                .eq(InterviewReport::getSessionId, session.getId())
                .orderByDesc(InterviewReport::getCreatedAt)
                .last("limit 1"));
        Instant now = Instant.now();
        boolean isNew = report == null;
        if (report == null) {
            report = new InterviewReport();
            report.setId(UUID.randomUUID().toString());
            report.setTaskId(session.getTaskId());
            report.setSessionId(session.getId());
            report.setCreatedAt(now);
        }
        report.setOverallScore(score.overallScore());
        report.setDimensionScoresJson(writeJson(score.dimensionScores()));
        report.setHighRiskQuestionsJson(writeJson(score.highRiskQuestions()));
        report.setWeaknessSummary(limit(content.weaknessSummary(), 5000));
        report.setReviewPlan(limit(content.reviewPlan(), 5000));
        report.setReportMarkdown(limit(content.reportMarkdown(), 20000));
        if (isNew) {
            interviewReportMapper.insert(report);
        } else {
            interviewReportMapper.updateById(report);
        }
        return report;
    }

    private GeneratedReportContent readReportContent(String systemPrompt, String originalUserPrompt, String content) {
        try {
            return parseAndValidateReport(content);
        } catch (BusinessException firstFailure) {
            String retryPrompt = """
                    上一轮输出不是合法报告 JSON，无法入库。

                    # 上一轮输出
                    %s

                    # 原始任务
                    %s

                    请重新输出合法 JSON。只输出 JSON 对象，不要 Markdown、不要代码块、不要解释。
                    JSON 根对象必须包含 weaknessSummary、reviewPlan、reportMarkdown。
                    """.formatted(limit(content, 3000), originalUserPrompt);
            String retryContent = llmClient.generateJson(systemPrompt, retryPrompt);
            try {
                return parseAndValidateReport(retryContent);
            } catch (BusinessException secondFailure) {
                throw BusinessException.badRequest("模型未返回可解析的报告 JSON，请重试");
            }
        }
    }

    private GeneratedReportContent parseAndValidateReport(String content) {
        GeneratedReportContent report = readJson(content, GeneratedReportContent.class);
        if (report == null
                || !StringUtils.hasText(report.weaknessSummary())
                || !StringUtils.hasText(report.reviewPlan())
                || !StringUtils.hasText(report.reportMarkdown())) {
            throw BusinessException.badRequest("Report result is missing required fields");
        }
        return report;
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

    private List<AnswerRecord> loadAnsweredRecords(String sessionId) {
        return loadRecords(sessionId).stream()
                .filter(record -> StringUtils.hasText(record.getUserAnswer()))
                .toList();
    }

    private List<AnswerRecord> loadRecords(String sessionId) {
        return answerRecordMapper.selectList(new LambdaQueryWrapper<AnswerRecord>()
                        .eq(AnswerRecord::getSessionId, sessionId))
                .stream()
                .sorted(Comparator.comparing(AnswerRecord::getCreatedAt))
                .toList();
    }

    private String buildRecordSummary(List<AnswerRecord> records) {
        StringBuilder builder = new StringBuilder();
        for (int index = 0; index < records.size(); index++) {
            AnswerRecord record = records.get(index);
            builder.append("## Round ").append(index + 1).append('\n');
            builder.append("recordId: ").append(record.getId()).append('\n');
            builder.append("问题: ").append(limit(record.getQuestionText(), 1000)).append('\n');
            if (StringUtils.hasText(record.getUserAnswer())) {
                builder.append("回答: ").append(limit(record.getUserAnswer(), 1200)).append('\n');
            }
            if (record.getScoreTotal() != null) {
                builder.append("总分: ").append(record.getScoreTotal()).append('\n');
            }
            if (StringUtils.hasText(record.getImprovementAdvice())) {
                builder.append("改进建议: ").append(limit(record.getImprovementAdvice(), 1000)).append('\n');
            }
            if (StringUtils.hasText(record.getBetterAnswer())) {
                builder.append("优化回答: ").append(limit(record.getBetterAnswer(), 1200)).append('\n');
            }
            builder.append('\n');
        }
        return builder.toString();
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
                throw BusinessException.badRequest("Could not parse generated structured report");
            }
        }
    }

    private static GeneratedReportContent fallbackReportContent(
            List<AnswerRecord> records,
            GeneratedSessionScore score
    ) {
        List<AnswerRecord> lowScoreRecords = records.stream()
                .filter(record -> record.getScoreTotal() != null)
                .sorted(Comparator.comparing(AnswerRecord::getScoreTotal))
                .limit(3)
                .toList();
        String weaknessSummary = score.overallScore() >= 75
                ? "本次回答具备基本项目关联和表达结构，但部分问题仍需要补充技术机制、异常路径和结果指标。"
                : "本次回答整体偏短或细节不足，主要短板是技术机制展开、项目证据和表达结构不够稳定。";
        String reviewPlan = "优先复盘低分问题；每题按“背景、职责、方案、取舍、结果”重写一版可直接复述的答案；再补齐相关技术机制和失败路径。";
        StringBuilder markdown = new StringBuilder();
        markdown.append("# 面试复盘报告\n\n");
        markdown.append("## 总体结论\n\n");
        markdown.append("总体评分：").append(score.overallScore()).append("。")
                .append(weaknessSummary)
                .append(" 本报告包含 AI 生成失败后的系统兜底内容，仅供复盘参考。\n\n");
        markdown.append("## 能力维度表现\n\n");
        score.dimensionScores().forEach(dimension -> markdown
                .append("- **")
                .append(dimension.name())
                .append("**：")
                .append(dimension.score())
                .append("，")
                .append(dimension.reason())
                .append('\n'));
        markdown.append("\n## 高风险问题\n\n");
        if (score.highRiskQuestions() == null || score.highRiskQuestions().isEmpty()) {
            markdown.append("本次没有明显高风险问题，但仍建议逐题补充项目证据和技术边界。\n");
        } else {
            score.highRiskQuestions().forEach(risk -> markdown
                    .append("- ")
                    .append(risk.question())
                    .append("：")
                    .append(risk.risk())
                    .append('\n'));
        }
        markdown.append("\n## 可复述优化回答\n\n");
        if (lowScoreRecords.isEmpty()) {
            markdown.append("暂无低分回答，建议从完整对话记录中挑选关键项目题继续打磨。\n");
        } else {
            lowScoreRecords.forEach(record -> markdown
                    .append("### ")
                    .append(limit(record.getQuestionText(), 120))
                    .append("\n\n")
                    .append(record.getBetterAnswer())
                    .append("\n\n"));
        }
        markdown.append("## 下一步复习计划\n\n");
        markdown.append(reviewPlan).append('\n');
        return new GeneratedReportContent(weaknessSummary, reviewPlan, markdown.toString());
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value == null ? List.of() : value);
        } catch (JsonProcessingException exception) {
            throw BusinessException.badRequest("Could not store report data");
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
        return value.substring(0, maxChars).trim();
    }
}
