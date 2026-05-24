package com.interviewlens.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.interviewlens.dto.response.ResumeParseResponse;
import com.interviewlens.dto.response.SourcePackageParseResponse;
import com.interviewlens.dto.response.TaskParseResultResponse;
import com.interviewlens.entity.AnswerRecord;
import com.interviewlens.entity.InterviewReport;
import com.interviewlens.entity.InterviewTask;
import com.interviewlens.entity.MockSession;
import com.interviewlens.enums.TargetRole;
import com.interviewlens.enums.TaskStatus;
import com.interviewlens.llm.LlmClient;
import com.interviewlens.mapper.AnswerRecordMapper;
import com.interviewlens.mapper.InterviewReportMapper;
import com.interviewlens.mapper.InterviewTaskMapper;
import com.interviewlens.mapper.MockSessionMapper;
import com.interviewlens.service.MaterialParseService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ReportControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InterviewTaskMapper interviewTaskMapper;

    @Autowired
    private MockSessionMapper mockSessionMapper;

    @Autowired
    private AnswerRecordMapper answerRecordMapper;

    @Autowired
    private InterviewReportMapper interviewReportMapper;

    @MockitoBean
    private MaterialParseService materialParseService;

    @MockitoBean
    private LlmClient llmClient;

    @BeforeEach
    void cleanTables() {
        interviewReportMapper.delete(null);
        answerRecordMapper.delete(null);
        mockSessionMapper.delete(null);
        interviewTaskMapper.delete(null);
    }

    @Test
    void generatesReportAfterSessionEndsAndBackfillsAnswerScores() throws Exception {
        String taskId = insertTask();
        String sessionId = insertSession(taskId, "COMPLETED");
        String firstRecordId = insertAnswerRecord(sessionId, "请介绍秒杀系统。", "我负责 Redis 预扣库存和接口限流。", 1);
        String secondRecordId = insertAnswerRecord(sessionId, "数据库一致性怎么保证？", "用订单落库和补偿任务保证最终一致。", 2);
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generateJson(anyString(), anyString()))
                .thenReturn(scoringJson(firstRecordId, secondRecordId))
                .thenReturn("""
                        {
                          "weaknessSummary": "回答能覆盖项目职责，但技术机制和失败路径展开不足。",
                          "reviewPlan": "优先复习 Redis 原子扣减、数据库事务边界和失败补偿表达。",
                          "reportMarkdown": "# 面试复盘报告\\n\\n## 总体结论\\n整体可继续打磨。\\n\\n## 能力维度表现\\n技术准确性需要加强。\\n\\n## 高风险问题\\n数据库一致性。\\n\\n## 可复述优化回答\\n我会补充 Lua 原子扣减和补偿任务。\\n\\n## 下一步复习计划\\n先复习一致性链路。"
                        }
                        """);

        mockMvc.perform(post("/api/mock-sessions/{sessionId}/report/generate", sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sessionId").value(sessionId))
                .andExpect(jsonPath("$.data.overallScore").value(76))
                .andExpect(jsonPath("$.data.dimensionScores[0].key").value("completeness"))
                .andExpect(jsonPath("$.data.highRiskQuestions[0].recordId").value(secondRecordId))
                .andExpect(jsonPath("$.data.records[0].scoreTotal").value(78))
                .andExpect(jsonPath("$.data.records[0].improvementAdvice", containsString("背景")));

        List<AnswerRecord> records = answerRecordMapper.selectList(new LambdaQueryWrapper<AnswerRecord>()
                .eq(AnswerRecord::getSessionId, sessionId)
                .orderByAsc(AnswerRecord::getCreatedAt));
        assertThat(records).hasSize(2);
        assertThat(records.get(0).getScoreTotal()).isEqualTo(78);
        assertThat(records.get(0).getScoreJson()).contains("technical_accuracy");
        assertThat(records.get(1).getBetterAnswer()).contains("失败补偿");

        List<InterviewReport> reports = interviewReportMapper.selectList(new LambdaQueryWrapper<InterviewReport>()
                .eq(InterviewReport::getSessionId, sessionId));
        assertThat(reports).hasSize(1);
        assertThat(reports.getFirst().getReportMarkdown()).contains("面试复盘报告");

        mockMvc.perform(get("/api/mock-sessions/{sessionId}/report", sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(reports.getFirst().getId()))
                .andExpect(jsonPath("$.data.reportMarkdown", containsString("总体结论")));
    }

    @Test
    void rejectsReportGenerationForActiveSession() throws Exception {
        String taskId = insertTask();
        String sessionId = insertSession(taskId, "ACTIVE");
        insertAnswerRecord(sessionId, "请介绍秒杀系统。", "我负责库存扣减。", 1);

        mockMvc.perform(post("/api/mock-sessions/{sessionId}/report/generate", sessionId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("先结束面试")));
    }

    @Test
    void fallsBackToConservativeScoringWhenModelReturnsInvalidScoreJson() throws Exception {
        String taskId = insertTask();
        String sessionId = insertSession(taskId, "COMPLETED");
        insertAnswerRecord(sessionId, "你如何设计 LangGraph4j 工作流？", "5", 1);
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generateJson(anyString(), anyString()))
                .thenReturn("这不是 JSON")
                .thenReturn("仍然不是 JSON")
                .thenReturn("""
                        {
                          "weaknessSummary": "回答过短，缺少节点定义、状态流转和异常处理。",
                          "reviewPlan": "先按工作流节点、状态、边和失败处理重写答案。",
                          "reportMarkdown": "# 面试复盘报告\\n\\n## 总体结论\\n回答过短。\\n\\n## 能力维度表现\\n完整度不足。\\n\\n## 高风险问题\\n工作流设计。\\n\\n## 可复述优化回答\\n我会按节点和状态说明。\\n\\n## 下一步复习计划\\n补齐 LangGraph4j 工作流表达。"
                        }
                        """);

        mockMvc.perform(post("/api/mock-sessions/{sessionId}/report/generate", sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overallScore").value(45))
                .andExpect(jsonPath("$.data.records[0].scoreTotal").value(45))
                .andExpect(jsonPath("$.data.records[0].improvementAdvice", containsString("背景")))
                .andExpect(jsonPath("$.data.highRiskQuestions[0].risk", containsString("保守风险标记")));
    }

    private String insertTask() {
        String taskId = UUID.randomUUID().toString();
        InterviewTask task = new InterviewTask(taskId, "Report generation", TargetRole.JAVA_BACKEND);
        task.setStatus(TaskStatus.READY);
        task.setProgress(100);
        interviewTaskMapper.insert(task);
        return taskId;
    }

    private String insertSession(String taskId, String status) {
        MockSession session = new MockSession();
        session.setId(UUID.randomUUID().toString());
        session.setTaskId(taskId);
        session.setStatus(status);
        session.setStartedAt(Instant.now().minusSeconds(300));
        if ("COMPLETED".equals(status)) {
            session.setEndedAt(Instant.now());
        }
        mockSessionMapper.insert(session);
        return session.getId();
    }

    private String insertAnswerRecord(String sessionId, String question, String answer, int order) {
        AnswerRecord record = new AnswerRecord();
        record.setId(UUID.randomUUID().toString());
        record.setSessionId(sessionId);
        record.setQuestionText(question);
        record.setUserAnswer(answer);
        record.setAiFollowUp("继续追问项目细节。");
        record.setCreatedAt(Instant.now().plusSeconds(order));
        answerRecordMapper.insert(record);
        return record.getId();
    }

    private static TaskParseResultResponse parseResult(String taskId) {
        return new TaskParseResultResponse(
                taskId,
                new ResumeParseResponse(
                        "resume-1",
                        "候选人有 Java 后端经验，做过 Spring Boot Redis 秒杀系统，负责库存扣减、接口限流和性能优化。"
                ),
                null,
                List.of(new SourcePackageParseResponse(
                        "source-1",
                        "flash-sale",
                        4,
                        1,
                        List.of("pom.xml", "src/main/java/com/demo/OrderService.java"),
                        List.of()
                )),
                Instant.now()
        );
    }

    private static String scoringJson(String firstRecordId, String secondRecordId) {
        return """
                {
                  "overallScore": 76,
                  "dimensionScores": %s,
                  "answerScores": [
                    {
                      "recordId": "%s",
                      "scoreTotal": 78,
                      "dimensions": %s,
                      "improvementAdvice": "补充项目背景、技术机制和可量化结果。",
                      "betterAnswer": "我在秒杀系统中主要负责 Redis 预扣库存和接口限流，会先用 Lua 脚本保证扣减原子性，再通过订单落库和补偿任务保证最终一致。"
                    },
                    {
                      "recordId": "%s",
                      "scoreTotal": 68,
                      "dimensions": %s,
                      "improvementAdvice": "需要讲清失败路径、幂等控制和补偿触发条件。",
                      "betterAnswer": "我会把一致性拆成 Redis 原子扣减、数据库事务落库、失败补偿和幂等校验四步说明，重点解释订单失败时如何释放或修正库存。"
                    }
                  ],
                  "highRiskQuestions": [
                    {
                      "recordId": "%s",
                      "question": "数据库一致性怎么保证？",
                      "score": 68,
                      "risk": "回答提到最终一致，但缺少失败路径和幂等细节。"
                    }
                  ]
                }
                """.formatted(dimensionsJson(76), firstRecordId, dimensionsJson(78), secondRecordId, dimensionsJson(68), secondRecordId);
    }

    private static String dimensionsJson(int score) {
        return """
                [
                  {"key":"completeness","name":"完整度","score":%d,"reason":"覆盖了主要职责，但细节仍可补充。"},
                  {"key":"technical_accuracy","name":"技术准确性","score":%d,"reason":"技术方向基本正确，需要补充边界。"},
                  {"key":"project_consistency","name":"项目一致性","score":%d,"reason":"能和项目经历对应。"},
                  {"key":"communication_structure","name":"表达结构","score":%d,"reason":"有基本结构，但层次可以更清晰。"},
                  {"key":"business_understanding","name":"业务理解","score":%d,"reason":"能说明业务目标。"},
                  {"key":"depth","name":"深度","score":%d,"reason":"深度不足，缺少机制展开。"},
                  {"key":"jd_match","name":"JD 匹配度","score":%d,"reason":"未提供 JD，按通用 Java 后端岗位要求评估。"}
                ]
                """.formatted(score, score, score, score, score, score, score);
    }
}
