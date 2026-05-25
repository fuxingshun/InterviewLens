package com.interviewlens.parser;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class ResumeQuestionFocusExtractor {

    private static final int MAX_SECTION_CHARS = 1200;

    public String extractForPrompt(String rawText) {
        if (!StringUtils.hasText(rawText)) {
            return "暂无可用于出题的专业技能、工作经历或项目经历。";
        }

        List<FocusedSection> sections = splitSections(rawText);
        List<FocusedSection> includedSections = sections.stream()
                .filter(ResumeQuestionFocusExtractor::shouldInclude)
                .sorted(Comparator.comparingInt(ResumeQuestionFocusExtractor::sectionPriority))
                .toList();

        StringBuilder builder = new StringBuilder();
        for (FocusedSection section : includedSections) {
            String content = compact(section.content());
            if (!StringUtils.hasText(content)) {
                continue;
            }
            builder.append("- ")
                    .append(section.title())
                    .append(" [")
                    .append(section.sectionType())
                    .append("]\n")
                    .append("  ")
                    .append(limit(content, MAX_SECTION_CHARS))
                    .append("\n");
        }

        if (builder.isEmpty()) {
            return "未识别到专业技能、工作经历或项目经历；请优先基于源码摘要和 JD 技能/职责匹配点出题，不要围绕教育、获奖或个人信息出题。";
        }
        return builder.toString().trim();
    }

    private static List<FocusedSection> splitSections(String rawText) {
        List<MutableFocusedSection> sections = new ArrayList<>();
        MutableFocusedSection current = null;
        for (String rawLine : rawText.split("\\R")) {
            String line = rawLine.trim();
            if (!StringUtils.hasText(line)) {
                continue;
            }

            SectionHeading heading = matchHeading(line);
            if (heading != null) {
                current = new MutableFocusedSection(heading.sectionType(), heading.title());
                sections.add(current);
                continue;
            }

            if (current == null) {
                current = new MutableFocusedSection("UNKNOWN", "未归类内容");
                sections.add(current);
            }
            current.append(line);
        }
        return sections.stream()
                .map(section -> new FocusedSection(section.sectionType(), section.title(), section.content()))
                .toList();
    }

    private static boolean shouldInclude(FocusedSection section) {
        return switch (section.sectionType()) {
            case "SKILLS", "WORK_EXPERIENCE", "PROJECT_EXPERIENCE" -> true;
            case "UNKNOWN" -> looksLikeTechnicalOrWorkContent(section.content()) && !looksLikeExcludedContent(section.content());
            default -> false;
        };
    }

    private static int sectionPriority(FocusedSection section) {
        return switch (section.sectionType()) {
            case "SKILLS" -> 0;
            case "WORK_EXPERIENCE" -> 1;
            case "PROJECT_EXPERIENCE" -> 2;
            default -> 3;
        };
    }

    private static SectionHeading matchHeading(String line) {
        String normalized = normalizeHeading(line);

        if (isHeadingLike(normalized, "基本信息", "个人信息", "basicinfo", "basicinformation", "personalinformation")) {
            return new SectionHeading("BASIC_INFO", line);
        }
        if (isHeadingLike(normalized, "教育经历", "教育背景", "education")) {
            return new SectionHeading("EDUCATION", line);
        }
        if (isHeadingLike(normalized, "工作经历", "工作经验", "实习经历", "主要工作", "工作内容", "职责描述",
                "workexperience", "experience", "employment", "professionalexperience")) {
            return new SectionHeading("WORK_EXPERIENCE", line);
        }
        if (isHeadingLike(normalized, "项目经历", "项目经验", "项目相关经历", "主要项目", "projectexperience", "projects")) {
            return new SectionHeading("PROJECT_EXPERIENCE", line);
        }
        if (isHeadingLike(normalized, "技能栈", "专业技能", "技能", "技术栈", "开发技术",
                "ai应用开发", "ai开发", "aiapplicationdevelopment", "technicalskills", "skills")) {
            return new SectionHeading("SKILLS", line);
        }
        if (isHeadingLike(normalized, "自我评价", "个人评价", "summary", "profile")) {
            return new SectionHeading("SELF_EVALUATION", line);
        }
        if (isHeadingLike(normalized, "获奖经历", "获奖情况", "荣誉奖项", "奖项荣誉", "荣誉", "奖学金",
                "awards", "honors", "scholarships")) {
            return new SectionHeading("AWARDS", line);
        }
        if (isHeadingLike(normalized, "证书", "资格证书", "认证证书", "certificates", "certifications")) {
            return new SectionHeading("CERTIFICATES", line);
        }
        if (isHeadingLike(normalized, "校园经历", "社团经历", "学生工作", "校园活动", "campusexperience")) {
            return new SectionHeading("CAMPUS_EXPERIENCE", line);
        }
        return null;
    }

    private static String normalizeHeading(String line) {
        return line
                .replace("：", "")
                .replace(":", "")
                .replace("#", "")
                .replace("-", "")
                .replace("•", "")
                .replace("·", "")
                .replace("|", "")
                .replaceAll("\\s+", "")
                .trim()
                .toLowerCase(Locale.ROOT);
    }

    private static boolean isHeadingLike(String value, String... candidates) {
        if (!StringUtils.hasText(value) || value.length() > 32) {
            return false;
        }
        for (String candidate : candidates) {
            if (value.equals(candidate) || value.contains(candidate)) {
                return true;
            }
        }
        return false;
    }

    private static boolean looksLikeTechnicalOrWorkContent(String value) {
        String normalized = value.toLowerCase(Locale.ROOT);
        return containsAny(normalized,
                "项目", "系统", "平台", "服务", "接口", "模块", "业务", "负责", "开发", "实现", "设计", "优化", "重构",
                "java", "spring", "redis", "mysql", "mq", "kafka", "agent", "rag", "llm", "ai", "prompt");
    }

    private static boolean looksLikeExcludedContent(String value) {
        String normalized = value.toLowerCase(Locale.ROOT);
        return containsAny(normalized,
                "教育", "学校", "学院", "本科", "硕士", "博士", "获奖", "奖项", "奖学金", "荣誉", "证书",
                "cet", "gpa", "university", "college", "award", "honor", "certificate");
    }

    private static boolean containsAny(String value, String... keywords) {
        for (String keyword : keywords) {
            if (value.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private static String compact(String value) {
        if (value == null) {
            return "";
        }
        return value.replaceAll("\\s+", " ").trim();
    }

    private static String limit(String value, int maxChars) {
        if (value.length() <= maxChars) {
            return value;
        }
        return value.substring(0, maxChars) + "\n[内容已截断]";
    }

    private record SectionHeading(String sectionType, String title) {
    }

    private record FocusedSection(String sectionType, String title, String content) {
    }

    private static final class MutableFocusedSection {
        private final String sectionType;
        private final String title;
        private final StringBuilder content = new StringBuilder();

        private MutableFocusedSection(String sectionType, String title) {
            this.sectionType = sectionType;
            this.title = title;
        }

        private String sectionType() {
            return sectionType;
        }

        private String title() {
            return title;
        }

        private void append(String line) {
            if (!content.isEmpty()) {
                content.append(' ');
            }
            content.append(line);
        }

        private String content() {
            return content.toString();
        }
    }
}
