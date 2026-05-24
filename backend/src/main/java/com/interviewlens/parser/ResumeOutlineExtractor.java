package com.interviewlens.parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class ResumeOutlineExtractor {

    private static final int MAX_PREVIEW_CHARS = 180;

    public ResumeOutline extract(String rawText) {
        if (!StringUtils.hasText(rawText)) {
            return new ResumeOutline(List.of());
        }

        List<MutableSection> sections = new ArrayList<>();
        MutableSection current = null;
        for (String rawLine : rawText.split("\\R")) {
            String line = rawLine.trim();
            if (!StringUtils.hasText(line)) {
                continue;
            }

            SectionHeading heading = matchHeading(line);
            if (heading != null) {
                current = new MutableSection(heading.sectionType(), heading.title());
                sections.add(current);
                continue;
            }

            if (current == null) {
                current = new MutableSection("UNKNOWN", "未归类内容");
                sections.add(current);
            }
            current.append(line);
        }

        List<ResumeSection> orderedSections = new ArrayList<>();
        for (int index = 0; index < sections.size(); index++) {
            MutableSection section = sections.get(index);
            orderedSections.add(new ResumeSection(
                    index + 1,
                    section.sectionType(),
                    section.title(),
                    limit(section.content().trim(), MAX_PREVIEW_CHARS)
            ));
        }
        return new ResumeOutline(orderedSections);
    }

    public String formatForPrompt(String rawText) {
        List<ResumeSection> sections = extract(rawText).sections();
        if (sections.isEmpty()) {
            return "暂无可识别的简历顺序大纲。";
        }

        StringBuilder builder = new StringBuilder();
        for (ResumeSection section : sections) {
            builder.append(section.order())
                    .append(". ")
                    .append(section.title())
                    .append(" [")
                    .append(section.sectionType())
                    .append("]");
            if (StringUtils.hasText(section.contentPreview())) {
                builder.append(": ").append(section.contentPreview());
            }
            builder.append('\n');
        }
        return builder.toString().trim();
    }

    private static SectionHeading matchHeading(String line) {
        String normalized = line
                .replace("：", "")
                .replace(":", "")
                .replace("#", "")
                .replace("-", "")
                .trim()
                .toLowerCase(Locale.ROOT);

        if (isAny(normalized, "基本信息", "个人信息", "basic info", "basic information", "personal information")) {
            return new SectionHeading("BASIC_INFO", line);
        }
        if (isAny(normalized, "教育经历", "教育背景", "education")) {
            return new SectionHeading("EDUCATION", line);
        }
        if (isAny(normalized, "工作经历", "工作经验", "实习经历", "work experience", "experience", "employment")) {
            return new SectionHeading("WORK_EXPERIENCE", line);
        }
        if (isAny(normalized, "项目经历", "项目经验", "project experience", "projects")) {
            return new SectionHeading("PROJECT_EXPERIENCE", line);
        }
        if (isAny(normalized, "技能栈", "专业技能", "技能", "technical skills", "skills")) {
            return new SectionHeading("SKILLS", line);
        }
        if (isAny(normalized, "自我评价", "个人评价", "summary", "profile")) {
            return new SectionHeading("SELF_EVALUATION", line);
        }
        return null;
    }

    private static boolean isAny(String value, String... candidates) {
        for (String candidate : candidates) {
            if (value.equals(candidate)) {
                return true;
            }
        }
        return false;
    }

    private static String limit(String value, int maxChars) {
        if (value.length() <= maxChars) {
            return value;
        }
        return value.substring(0, maxChars) + "...";
    }

    public record ResumeOutline(List<ResumeSection> sections) {
    }

    public record ResumeSection(int order, String sectionType, String title, String contentPreview) {
    }

    private record SectionHeading(String sectionType, String title) {
    }

    private static final class MutableSection {
        private final String sectionType;
        private final String title;
        private final StringBuilder content = new StringBuilder();

        private MutableSection(String sectionType, String title) {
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
