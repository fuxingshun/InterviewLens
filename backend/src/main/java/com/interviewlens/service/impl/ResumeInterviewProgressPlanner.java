package com.interviewlens.service.impl;

import com.interviewlens.dto.request.ConversationMessageRequest;
import com.interviewlens.parser.ResumeOutlineExtractor.ResumeItem;
import com.interviewlens.parser.ResumeOutlineExtractor.ResumeOutline;
import com.interviewlens.parser.ResumeOutlineExtractor.ResumeSection;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class ResumeInterviewProgressPlanner {

    private static final int MAX_ROUNDS_PER_TOPIC = 3;

    public String formatProgress(ResumeOutline outline, List<ConversationMessageRequest> messages) {
        List<ResumeTopic> topics = flattenTopics(outline);
        if (topics.isEmpty()) {
            return """
                    当前简历主题: 暂无可识别主题
                    当前主题追问轮次: 第 1 轮 / 计划 1-3 轮
                    上一轮回答偏泛: 否
                    推进指令: 先围绕简历靠前内容提一个具体问题，不要随机跳到后续材料。
                    """;
        }

        int answeredQuestionCount = countUserAnswers(messages);
        String lastUserAnswer = lastUserAnswer(messages);
        boolean vagueAnswer = answeredQuestionCount > 0 && isVagueAnswer(lastUserAnswer);

        int topicIndex;
        int round;
        String instruction;
        if (answeredQuestionCount == 0) {
            topicIndex = 0;
            round = 1;
            instruction = "从当前主题开始提问，先确认候选人在该经历或项目中的职责、背景和关键动作。";
        } else if (answeredQuestionCount % MAX_ROUNDS_PER_TOPIC == 0) {
            topicIndex = answeredQuestionCount / MAX_ROUNDS_PER_TOPIC;
            round = 1;
            instruction = "当前主题已经完成 3 轮左右追问，可以进入简历中的下一个主题。";
        } else if (vagueAnswer) {
            topicIndex = Math.max(0, (answeredQuestionCount - 1) / MAX_ROUNDS_PER_TOPIC);
            round = Math.min(MAX_ROUNDS_PER_TOPIC, ((answeredQuestionCount - 1) % MAX_ROUNDS_PER_TOPIC) + 2);
            instruction = "上一轮回答偏泛，必须继续追问当前主题的具体细节，不要进入下一个简历点。";
        } else {
            topicIndex = answeredQuestionCount / MAX_ROUNDS_PER_TOPIC;
            round = (answeredQuestionCount % MAX_ROUNDS_PER_TOPIC) + 1;
            instruction = "继续围绕当前主题追问，优先验证技术机制、个人职责、取舍、结果或复盘。";
        }

        ResumeTopic topic = topics.get(Math.min(topicIndex, topics.size() - 1));
        return """
                当前简历主题: %s
                resumeSectionOrder: %d
                sectionType: %s
                experienceOrder: %s
                projectOrder: %s
                当前主题追问轮次: 第 %d 轮 / 计划 1-3 轮
                上一轮回答偏泛: %s
                推进指令: %s
                """.formatted(
                topic.description(),
                topic.resumeSectionOrder(),
                topic.sectionType(),
                valueOrDash(topic.experienceOrder()),
                valueOrDash(topic.projectOrder()),
                round,
                vagueAnswer ? "是" : "否",
                instruction
        ).trim();
    }

    private static List<ResumeTopic> flattenTopics(ResumeOutline outline) {
        List<ResumeTopic> topics = new ArrayList<>();
        if (outline == null || outline.sections() == null) {
            return topics;
        }
        for (ResumeSection section : outline.sections()) {
            if (!isInterviewFocusSection(section.sectionType())) {
                continue;
            }
            if (section.items() != null && !section.items().isEmpty()) {
                for (ResumeItem item : section.items()) {
                    topics.add(new ResumeTopic(
                            item.resumeSectionOrder(),
                            section.sectionType(),
                            item.experienceOrder(),
                            item.projectOrder(),
                            item.title() + " - " + item.contentPreview()
                    ));
                }
            } else {
                topics.add(new ResumeTopic(
                        section.order(),
                        section.sectionType(),
                        null,
                        null,
                        section.title() + " - " + section.contentPreview()
                ));
            }
        }
        return topics.stream()
                .sorted(Comparator.comparingInt(ResumeInterviewProgressPlanner::topicPriority))
                .toList();
    }

    private static boolean isInterviewFocusSection(String sectionType) {
        return "SKILLS".equals(sectionType)
                || "WORK_EXPERIENCE".equals(sectionType)
                || "PROJECT_EXPERIENCE".equals(sectionType);
    }

    private static int topicPriority(ResumeTopic topic) {
        return switch (topic.sectionType()) {
            case "SKILLS" -> 0;
            case "WORK_EXPERIENCE" -> 1;
            case "PROJECT_EXPERIENCE" -> 2;
            default -> 3;
        };
    }

    private static int countUserAnswers(List<ConversationMessageRequest> messages) {
        if (messages == null) {
            return 0;
        }
        int count = 0;
        for (ConversationMessageRequest message : messages) {
            if (message != null
                    && "USER".equalsIgnoreCase(message.role())
                    && StringUtils.hasText(message.content())) {
                count++;
            }
        }
        return count;
    }

    private static String lastUserAnswer(List<ConversationMessageRequest> messages) {
        if (messages == null) {
            return "";
        }
        String answer = "";
        for (ConversationMessageRequest message : messages) {
            if (message != null
                    && "USER".equalsIgnoreCase(message.role())
                    && StringUtils.hasText(message.content())) {
                answer = message.content().trim();
            }
        }
        return answer;
    }

    private static boolean isVagueAnswer(String answer) {
        if (!StringUtils.hasText(answer)) {
            return true;
        }
        String normalized = answer.replaceAll("\\s+", "");
        if (normalized.length() < 45) {
            return true;
        }
        if (normalized.length() >= 70) {
            return false;
        }
        int detailSignals = 0;
        for (String signal : List.of(
                "因为", "所以", "具体", "例如", "负责", "实现", "设计", "优化", "指标",
                "并发", "事务", "一致性", "降级", "限流", "缓存", "数据库", "Redis", "Spring",
                "接口", "耗时", "上线", "失败", "补偿", "告警", "幂等", "压测"
        )) {
            if (answer.contains(signal)) {
                detailSignals++;
            }
        }
        return detailSignals < 2;
    }

    private static String valueOrDash(Integer value) {
        return value == null ? "-" : String.valueOf(value);
    }

    private record ResumeTopic(
            int resumeSectionOrder,
            String sectionType,
            Integer experienceOrder,
            Integer projectOrder,
            String description
    ) {
    }
}
