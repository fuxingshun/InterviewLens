package com.interviewlens.service.impl;

import com.interviewlens.common.error.BusinessException;
import com.interviewlens.config.StorageProperties;
import com.interviewlens.dto.response.SourcePackageParseResponse;
import com.interviewlens.dto.response.TaskParseResultResponse;
import com.interviewlens.llm.LlmClient;
import com.interviewlens.parser.ResumeQuestionFocusExtractor;
import com.interviewlens.service.GeneratedQuestionBankMarkdown;
import com.interviewlens.service.MaterialParseService;
import com.interviewlens.service.PromptTemplateService;
import com.interviewlens.service.QuestionBankMarkdownService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class QuestionBankMarkdownServiceImpl implements QuestionBankMarkdownService {

    private static final String MARKDOWN_PROMPT = "question-bank-markdown-system.md";
    private static final int MAX_RESUME_CONTEXT_CHARS = 6000;
    private static final int MAX_JD_CONTEXT_CHARS = 2500;
    private static final int MAX_SOURCE_CONTEXT_CHARS = 5000;
    private static final Pattern QUESTION_PATTERN = Pattern.compile("(?:问题|Q|Question)\\s*\\d+\\s*[:：.、-]", Pattern.CASE_INSENSITIVE);
    private static final Pattern ANSWER_PATTERN = Pattern.compile("(?:参考答案|参考回答|答案|Answer)\\s*[:：]", Pattern.CASE_INSENSITIVE);
    private static final DateTimeFormatter FILE_TIME_FORMATTER = DateTimeFormatter
            .ofPattern("yyyyMMdd-HHmmss")
            .withZone(ZoneId.systemDefault());

    private final MaterialParseService materialParseService;
    private final ResumeQuestionFocusExtractor resumeQuestionFocusExtractor;
    private final PromptTemplateService promptTemplateService;
    private final LlmClient llmClient;
    private final Path rootPath;

    public QuestionBankMarkdownServiceImpl(
            MaterialParseService materialParseService,
            ResumeQuestionFocusExtractor resumeQuestionFocusExtractor,
            PromptTemplateService promptTemplateService,
            LlmClient llmClient,
            StorageProperties storageProperties
    ) {
        this.materialParseService = materialParseService;
        this.resumeQuestionFocusExtractor = resumeQuestionFocusExtractor;
        this.promptTemplateService = promptTemplateService;
        this.llmClient = llmClient;
        this.rootPath = Path.of(storageProperties.rootPath()).toAbsolutePath().normalize();
    }

    @Override
    public GeneratedQuestionBankMarkdown generateMarkdown(String taskId, int questionCount) {
        TaskParseResultResponse parseResult = materialParseService.getParseResult(taskId);
        String systemPrompt = promptTemplateService.load(MARKDOWN_PROMPT);
        String userPrompt = buildUserPrompt(parseResult, questionCount);
        String firstContent = llmClient.generate(systemPrompt, userPrompt);
        String markdown = prepareMarkdownForDownload(firstContent, questionCount);

        if (!isValidMarkdown(markdown, questionCount)) {
            String retryPrompt = """
                    上一轮输出不符合 Markdown 题库格式。

                    # 上一轮输出
                    %s

                    # 原始任务
                    %s

                    请重新生成完整 Markdown。必须包含“面试问题与参考答案”标题，必须包含 %d 个连续编号的问题，每题都有“参考答案：”，最后必须有“总结”。
                    只输出 Markdown 正文，不要代码块，不要解释。
                    """.formatted(limit(markdown, 5000), userPrompt, questionCount);
            markdown = prepareMarkdownForDownload(llmClient.generate(systemPrompt, retryPrompt), questionCount);
        }

        if (!isValidMarkdown(markdown, questionCount)) {
            if (!StringUtils.hasText(markdown)) {
                throw BusinessException.badRequest("模型未返回可保存的 Markdown 题库，请重试");
            }
            markdown = appendQualityNotice(markdown, questionCount);
        }

        return writeMarkdown(taskId, markdown, questionCount);
    }

    private String buildUserPrompt(TaskParseResultResponse parseResult, int questionCount) {
        return """
                # 生成目标
                请一次性生成 %d 道面试问题和参考答案，输出为可直接下载的 Markdown 文件正文。

                # 格式要求
                - 使用一级标题：# 📋 面试问题与参考答案
                - 按技术主题分成若干二级标题，例如 Java 基础与核心技术、Spring 框架与微服务、数据库与缓存优化、AI 应用开发、系统设计与性能优化、项目难点与开放性思考。
                - 每道题格式必须是：**问题 N：...**
                - 每道题后必须有：**参考答案：**
                - 题目之间使用 `---` 分隔。
                - 最后增加 `## 🎯 总结`，总结覆盖的方向和复习建议。

                # 候选人材料
                %s
                """.formatted(questionCount, buildMaterialContext(parseResult));
    }

    private String buildMaterialContext(TaskParseResultResponse parseResult) {
        StringBuilder builder = new StringBuilder();
        builder.append("任务ID: ").append(parseResult.taskId()).append("\n\n");
        builder.append("简历出题关注内容（专业技能优先，已排除教育经历、获奖证书、校园经历、个人信息等低相关内容）:\n");
        if (parseResult.resume() != null && StringUtils.hasText(parseResult.resume().rawText())) {
            builder.append(limit(resumeQuestionFocusExtractor.extractForPrompt(parseResult.resume().rawText()), MAX_RESUME_CONTEXT_CHARS));
        } else {
            builder.append("暂无简历文本。");
        }
        builder.append("\n\n");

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
            if (builder.length() >= MAX_SOURCE_CONTEXT_CHARS + MAX_RESUME_CONTEXT_CHARS + MAX_JD_CONTEXT_CHARS) {
                builder.append("[源码摘要较长，后续已截断]\n");
                break;
            }
        }
        return builder.toString();
    }

    private GeneratedQuestionBankMarkdown writeMarkdown(String taskId, String markdown, int questionCount) {
        Instant now = Instant.now();
        String fileName = "interview-question-bank-" + FILE_TIME_FORMATTER.format(now) + ".md";
        Path taskDirectory = rootPath.resolve("generated").resolve(taskId).normalize();
        Path target = taskDirectory.resolve(fileName).normalize();
        if (!target.startsWith(taskDirectory)) {
            throw BusinessException.badRequest("Invalid generated file path");
        }

        try {
            Files.createDirectories(taskDirectory);
            Files.writeString(target, markdown.endsWith("\n") ? markdown : markdown + "\n", StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "Markdown 题库文件保存失败");
        }
        return new GeneratedQuestionBankMarkdown(taskId, fileName, target, questionCount, now);
    }

    private static boolean isValidMarkdown(String markdown, int expectedQuestionCount) {
        if (!StringUtils.hasText(markdown)) {
            return false;
        }
        int questionCount = countMatches(QUESTION_PATTERN, markdown);
        int answerCount = countMatches(ANSWER_PATTERN, markdown);
        return (markdown.contains("面试问题与参考答案") || markdown.contains("面试题库"))
                && markdown.contains("总结")
                && questionCount >= Math.max(1, expectedQuestionCount / 2)
                && answerCount >= Math.max(1, expectedQuestionCount / 2);
    }

    private static int countMatches(Pattern pattern, String value) {
        Matcher matcher = pattern.matcher(value);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }

    private static String normalizeMarkdown(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        String markdown = value.trim();
        if (markdown.startsWith("```")) {
            int firstLineEnd = markdown.indexOf('\n');
            int lastFence = markdown.lastIndexOf("```");
            if (firstLineEnd >= 0 && lastFence > firstLineEnd) {
                markdown = markdown.substring(firstLineEnd + 1, lastFence).trim();
            }
        }
        return markdown.replace("\r\n", "\n").replace('\r', '\n').trim();
    }

    private static String prepareMarkdownForDownload(String value, int questionCount) {
        String markdown = normalizeMarkdown(value);
        if (!StringUtils.hasText(markdown)) {
            return "";
        }
        markdown = markdown.replaceAll("(?im)^\\s*#{1,6}\\s*(?:Q|Question)\\s*(\\d+)\\s*[:：.、-]\\s*(.+)$", "**问题 $1：$2**");
        markdown = markdown.replaceAll("(?im)^\\s*\\*\\*\\s*(?:Q|Question)\\s*(\\d+)\\s*[:：.、-]\\s*(.+?)\\s*\\*\\*\\s*$", "**问题 $1：$2**");
        markdown = markdown.replaceAll("(?m)^\\s*\\*\\*\\s*(?:答案|参考回答|Answer)\\s*[:：]\\s*\\*\\*\\s*$", "**参考答案：**");
        markdown = markdown.replaceAll("(?m)^\\s*(?:答案|参考回答|Answer)\\s*[:：]\\s*$", "**参考答案：**");
        markdown = ensureTitle(markdown);
        markdown = ensureSummary(markdown, questionCount);
        return markdown.trim();
    }

    private static String ensureTitle(String markdown) {
        if (markdown.contains("面试问题与参考答案") || markdown.contains("面试题库")) {
            return markdown;
        }
        return "# 📋 面试问题与参考答案\n\n" + markdown;
    }

    private static String ensureSummary(String markdown, int questionCount) {
        if (markdown.contains("总结")) {
            return markdown;
        }
        return markdown + """

                ---

                ## 🎯 总结

                以上是针对你简历和项目源码的 %d 个面试问题和参考答案，建议结合项目代码、关键实现细节和实际数据继续复习。
                """.formatted(questionCount);
    }

    private static String appendQualityNotice(String markdown, int questionCount) {
        if (markdown.contains("生成质量提示")) {
            return markdown;
        }
        return markdown + """

                ---

                > 生成质量提示：模型本次返回的题目或答案数量未完全达到 %d 道的标准格式，已先保存可用内容。建议重新生成一次以获得更完整的题库。
                """.formatted(questionCount);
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
