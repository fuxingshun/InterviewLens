package com.interviewlens.controller;

import static org.hamcrest.Matchers.containsString;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interviewlens.entity.AnswerRecord;
import com.interviewlens.entity.InterviewTask;
import com.interviewlens.entity.MockSession;
import com.interviewlens.enums.TargetRole;
import com.interviewlens.enums.TaskStatus;
import com.interviewlens.dto.response.ResumeParseResponse;
import com.interviewlens.dto.response.SourcePackageParseResponse;
import com.interviewlens.dto.response.TaskParseResultResponse;
import com.interviewlens.llm.LlmClient;
import com.interviewlens.mapper.AnswerRecordMapper;
import com.interviewlens.mapper.InterviewTaskMapper;
import com.interviewlens.mapper.MockSessionMapper;
import com.interviewlens.service.MaterialParseService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class MockInterviewControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InterviewTaskMapper interviewTaskMapper;

    @Autowired
    private MockSessionMapper mockSessionMapper;

    @Autowired
    private AnswerRecordMapper answerRecordMapper;

    @MockitoBean
    private MaterialParseService materialParseService;

    @MockitoBean
    private LlmClient llmClient;

    @Test
    void createsPersistentMockSessionWithOpeningQuestion() throws Exception {
        String taskId = insertTask();
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generate(anyString(), anyString()))
                .thenReturn("请先介绍一下你在秒杀系统中的职责。");

        String response = mockMvc.perform(post("/api/tasks/{taskId}/mock-sessions", taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.taskId").value(taskId))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.messages[0].role").value("AI"))
                .andExpect(jsonPath("$.data.messages[0].content", containsString("秒杀系统")))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String sessionId = extractSessionId(response);
        MockSession session = mockSessionMapper.selectById(sessionId);
        assertThat(session).isNotNull();
        assertThat(session.getTaskId()).isEqualTo(taskId);

        List<AnswerRecord> records = answerRecordMapper.selectList(new LambdaQueryWrapper<AnswerRecord>()
                .eq(AnswerRecord::getSessionId, sessionId));
        assertThat(records).hasSize(1);
        assertThat(records.getFirst().getQuestionText()).contains("秒杀系统");
        assertThat(records.getFirst().getUserAnswer()).isNull();
    }

    @Test
    void submitsAnswerPersistsRoundAndRestoresConversation() throws Exception {
        String taskId = insertTask();
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generate(anyString(), anyString()))
                .thenReturn("请先介绍一下你在秒杀系统中的职责。")
                .thenReturn("你提到库存扣减，Redis 和数据库一致性怎么保证？");

        String createResponse = mockMvc.perform(post("/api/tasks/{taskId}/mock-sessions", taskId))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String sessionId = extractSessionId(createResponse);

        mockMvc.perform(post("/api/mock-sessions/{sessionId}/answers", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "answer": "我负责库存扣减和接口限流，主要用 Redis 预扣库存。"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.messages[0].content", containsString("秒杀系统")))
                .andExpect(jsonPath("$.data.messages[1].role").value("USER"))
                .andExpect(jsonPath("$.data.messages[1].content", containsString("库存扣减")))
                .andExpect(jsonPath("$.data.messages[2].content", containsString("一致性")));

        List<AnswerRecord> records = answerRecordMapper.selectList(new LambdaQueryWrapper<AnswerRecord>()
                .eq(AnswerRecord::getSessionId, sessionId)
                .orderByAsc(AnswerRecord::getCreatedAt));
        assertThat(records).hasSize(2);
        assertThat(records.get(0).getUserAnswer()).contains("Redis 预扣库存");
        assertThat(records.get(0).getAiFollowUp()).contains("一致性");
        assertThat(records.get(1).getQuestionText()).contains("一致性");
        assertThat(records.get(1).getUserAnswer()).isNull();

        mockMvc.perform(get("/api/mock-sessions/{sessionId}", sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(sessionId))
                .andExpect(jsonPath("$.data.messages[2].content", containsString("一致性")));
    }

    @Test
    void creatingSessionForTaskReusesActiveSessionInsteadOfStartingOver() throws Exception {
        String taskId = insertTask();
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generate(anyString(), anyString()))
                .thenReturn("请先介绍一下你在秒杀系统中的职责。")
                .thenReturn("你提到库存扣减，Redis 和数据库一致性怎么保证？");

        String createResponse = mockMvc.perform(post("/api/tasks/{taskId}/mock-sessions", taskId))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String sessionId = extractSessionId(createResponse);

        mockMvc.perform(post("/api/mock-sessions/{sessionId}/answers", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "answer": "我负责库存扣减和接口限流，主要用 Redis 预扣库存。"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/tasks/{taskId}/mock-sessions", taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(sessionId))
                .andExpect(jsonPath("$.data.messages[1].content", containsString("Redis 预扣库存")))
                .andExpect(jsonPath("$.data.messages[2].content", containsString("一致性")));

        List<MockSession> sessions = mockSessionMapper.selectList(new LambdaQueryWrapper<MockSession>()
                .eq(MockSession::getTaskId, taskId));
        assertThat(sessions).hasSize(1);
        verify(llmClient, times(2)).generate(anyString(), anyString());
    }

    @Test
    void creatingSessionForTaskRestoresLatestCompletedSession() throws Exception {
        String taskId = insertTask();
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generate(anyString(), anyString()))
                .thenReturn("请先介绍一下你在秒杀系统中的职责。");

        String createResponse = mockMvc.perform(post("/api/tasks/{taskId}/mock-sessions", taskId))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String sessionId = extractSessionId(createResponse);

        mockMvc.perform(post("/api/mock-sessions/{sessionId}/end", sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        mockMvc.perform(post("/api/tasks/{taskId}/mock-sessions", taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(sessionId))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.messages[0].content", containsString("秒杀系统")));

        MockSession restoredSession = mockSessionMapper.selectById(sessionId);
        assertThat(restoredSession.getStatus()).isEqualTo("ACTIVE");
        assertThat(restoredSession.getEndedAt()).isNull();
        verify(llmClient, times(1)).generate(anyString(), anyString());
    }

    @Test
    void persistentSessionPromptIncludesAskedQuestionList() throws Exception {
        String taskId = insertTask();
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generate(anyString(), anyString()))
                .thenReturn("请先介绍一下你在秒杀系统中的职责。")
                .thenReturn("你提到 Redis 预扣库存，失败回滚怎么处理？");

        String createResponse = mockMvc.perform(post("/api/tasks/{taskId}/mock-sessions", taskId))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String sessionId = extractSessionId(createResponse);

        mockMvc.perform(post("/api/mock-sessions/{sessionId}/answers", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "answer": "我主要做 Redis 预扣库存。"
                                }
                                """))
                .andExpect(status().isOk());

        ArgumentCaptor<String> userPrompt = ArgumentCaptor.forClass(String.class);
        verify(llmClient, times(2)).generate(anyString(), userPrompt.capture());

        String secondPrompt = userPrompt.getAllValues().get(1);
        assertThat(secondPrompt)
                .contains("# 已问问题列表")
                .contains("请先介绍一下你在秒杀系统中的职责")
                .contains("下一问不得重复上述已问问题");
    }

    @Test
    void persistentSessionPromptTracksResumeTopicAndFollowUpRoundForVagueAnswers() throws Exception {
        String taskId = insertTask();
        when(materialParseService.getParseResult(taskId)).thenReturn(projectOrderedParseResult(taskId));
        when(llmClient.generate(anyString(), anyString()))
                .thenReturn("请先介绍一下你在订单系统项目中的职责。")
                .thenReturn("你说参与开发，具体负责了哪个模块、用了什么方案、结果如何？");

        String createResponse = mockMvc.perform(post("/api/tasks/{taskId}/mock-sessions", taskId))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String sessionId = extractSessionId(createResponse);

        mockMvc.perform(post("/api/mock-sessions/{sessionId}/answers", sessionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "answer": "我参与了开发。"
                                }
                                """))
                .andExpect(status().isOk());

        ArgumentCaptor<String> userPrompt = ArgumentCaptor.forClass(String.class);
        verify(llmClient, times(2)).generate(anyString(), userPrompt.capture());

        String secondPrompt = userPrompt.getAllValues().get(1);
        assertThat(secondPrompt)
                .contains("# 简历推进状态")
                .contains("sectionType: SKILLS")
                .contains("projectOrder: -")
                .contains("当前主题追问轮次: 第 2 轮")
                .contains("上一轮回答偏泛: 是")
                .contains("必须继续追问当前主题");
    }

    @Test
    void endsPersistentMockSession() throws Exception {
        String taskId = insertTask();
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generate(anyString(), anyString()))
                .thenReturn("请先介绍一下你在秒杀系统中的职责。");

        String createResponse = mockMvc.perform(post("/api/tasks/{taskId}/mock-sessions", taskId))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String sessionId = extractSessionId(createResponse);

        mockMvc.perform(post("/api/mock-sessions/{sessionId}/end", sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        MockSession session = mockSessionMapper.selectById(sessionId);
        assertThat(session.getStatus()).isEqualTo("COMPLETED");
        assertThat(session.getEndedAt()).isNotNull();
    }

    @Test
    void generatesNextQuestionFromParsedMaterialsAndConversation() throws Exception {
        String taskId = "task-1";
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generate(contains("资深技术面试官"), contains("Spring Boot Redis 秒杀系统")))
                .thenReturn("你在秒杀系统里如何处理 Redis 库存扣减的一致性？");

        mockMvc.perform(post("/api/tasks/{taskId}/mock-interview/messages", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "messages": [
                                    {"role": "AI", "content": "请先做一下自我介绍。"},
                                    {"role": "USER", "content": "我做过 Spring Boot Redis 秒杀系统。"}
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.role").value("AI"))
                .andExpect(jsonPath("$.data.content", containsString("Redis 库存扣减")));

        verify(llmClient).generate(contains("资深技术面试官"), contains("Spring Boot Redis 秒杀系统"));
    }

    @Test
    void questionPromptGuidesResumeOrderAndFollowUpInsteadOfChecklistScanning() throws Exception {
        String taskId = "task-1";
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generate(anyString(), anyString())).thenReturn("你刚才提到 Redis 扣减库存，能展开说说并发一致性怎么保证吗？");

        mockMvc.perform(post("/api/tasks/{taskId}/mock-interview/messages", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "messages": [
                                    {"role": "AI", "content": "请介绍一下秒杀系统。"},
                                    {"role": "USER", "content": "我主要用了 Redis 做库存扣减。"}
                                  ]
                                }
                                """))
                .andExpect(status().isOk());

        ArgumentCaptor<String> systemPrompt = ArgumentCaptor.forClass(String.class);
        verify(llmClient).generate(systemPrompt.capture(), contains("Redis 做库存扣减"));

        assertThat(systemPrompt.getValue())
                .contains("开场或新主题优先从专业技能切入")
                .contains("技能使用场景 -> 项目/工作解决的问题 -> 最难点")
                .contains("优先基于候选人的上一轮回答继续追问")
                .contains("每个核心主题通常追问 1 到 3 轮")
                .contains("不要像清单一样把材料要点逐条扫完");
    }

    @Test
    void questionUserPromptUsesFocusedResumeOutlineWithSkillsFirst() throws Exception {
        String taskId = "task-ordered-resume";
        when(materialParseService.getParseResult(taskId)).thenReturn(new TaskParseResultResponse(
                taskId,
                new ResumeParseResponse(
                        "resume-ordered",
                        """
                                教育经历
                                北京某大学 软件工程 本科

                                工作经历
                                某科技公司 Java 后端开发，负责交易链路稳定性。

                                项目经历
                                Spring Boot Redis 秒杀系统，负责库存扣减和接口限流。

                                技能栈
                                Java, Spring Boot, Redis
                                """
                ),
                null,
                List.of(),
                Instant.now()
        ));
        when(llmClient.generate(anyString(), anyString())).thenReturn("你先介绍一下第一段工作经历。");

        mockMvc.perform(post("/api/tasks/{taskId}/mock-interview/messages", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "messages": []
                                }
                                """))
                .andExpect(status().isOk());

        ArgumentCaptor<String> userPrompt = ArgumentCaptor.forClass(String.class);
        verify(llmClient).generate(anyString(), userPrompt.capture());

        String prompt = userPrompt.getValue();
        assertThat(prompt).contains("# 简历顺序大纲");
        assertThat(prompt)
                .contains("工作经历", "项目经历", "技能栈", "Java", "Spring Boot", "Redis")
                .doesNotContain("北京某大学");
        assertThat(prompt.indexOf("技能栈")).isLessThan(prompt.indexOf("工作经历"));
        assertThat(prompt.indexOf("工作经历")).isLessThan(prompt.indexOf("项目经历"));
    }

    @Test
    void questionUserPromptMovesToNextResumeTopicAfterThreeConcreteAnswers() throws Exception {
        String taskId = "task-resume-topic-next";
        when(materialParseService.getParseResult(taskId)).thenReturn(projectOrderedParseResult(taskId));
        when(llmClient.generate(anyString(), anyString())).thenReturn("接下来我们看第二个项目。");

        mockMvc.perform(post("/api/tasks/{taskId}/mock-interview/messages", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "messages": [
                                    {"role": "AI", "content": "请介绍订单系统项目。"},
                                    {"role": "USER", "content": "我负责订单系统的核心链路设计，具体实现了 Spring Boot 接口、事务边界和 Redis 缓存优化，并用压测指标验证吞吐提升。"},
                                    {"role": "AI", "content": "事务边界怎么设计？"},
                                    {"role": "USER", "content": "因为下单和库存一致性要求高，所以我把数据库事务控制在订单落库和状态变更内，缓存用异步失效补偿，避免长事务。"},
                                    {"role": "AI", "content": "结果如何复盘？"},
                                    {"role": "USER", "content": "上线后接口耗时降低，失败补偿能覆盖异常场景，我也复盘了库存扣减幂等和告警指标。"}
                                  ]
                                }
                                """))
                .andExpect(status().isOk());

        ArgumentCaptor<String> userPrompt = ArgumentCaptor.forClass(String.class);
        verify(llmClient).generate(anyString(), userPrompt.capture());

        assertThat(userPrompt.getValue())
                .contains("当前简历主题: 订单系统项目")
                .contains("projectOrder: 1")
                .contains("当前主题追问轮次: 第 1 轮")
                .contains("可以进入简历中的下一个主题");
    }

    @Test
    void repeatedQuestionRequestsIncludeUniqueGenerationContext() throws Exception {
        String taskId = "task-1";
        String requestBody = """
                {
                  "messages": []
                }
                """;
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generate(anyString(), anyString()))
                .thenReturn("请先介绍一下你在秒杀系统中的职责。")
                .thenReturn("你在秒杀系统里遇到过哪些并发一致性问题？");

        mockMvc.perform(post("/api/tasks/{taskId}/mock-interview/messages", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/tasks/{taskId}/mock-interview/messages", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk());

        ArgumentCaptor<String> userPrompt = ArgumentCaptor.forClass(String.class);
        verify(llmClient, times(2)).generate(anyString(), userPrompt.capture());

        assertThat(userPrompt.getAllValues())
                .hasSize(2)
                .allSatisfy(prompt -> assertThat(prompt).contains("generationRequestId"));
        assertThat(userPrompt.getAllValues().get(0)).isNotEqualTo(userPrompt.getAllValues().get(1));
    }

    @Test
    void generatesAnswerDraftFromParsedMaterialsAndCurrentQuestion() throws Exception {
        String taskId = "task-1";
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generate(contains("候选人作答教练"), contains("如何介绍秒杀系统")))
                .thenReturn("我会从背景、职责、技术方案和结果四部分介绍秒杀系统。");

        mockMvc.perform(post("/api/tasks/{taskId}/mock-interview/answer-draft", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "question": "如何介绍秒杀系统？",
                                  "messages": [
                                    {"role": "AI", "content": "请介绍一个项目。"}
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content", containsString("四部分")));

        verify(llmClient).generate(contains("候选人作答教练"), contains("如何介绍秒杀系统"));
    }

    @Test
    void answerDraftPromptUsesFocusedResumeContext() throws Exception {
        String taskId = "task-answer-focus";
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResultWithEducationAndAwards(taskId));
        when(llmClient.generate(anyString(), anyString()))
                .thenReturn("我会围绕题库生成链路说明自己的职责、上下文过滤方案和质量验证方式。");

        mockMvc.perform(post("/api/tasks/{taskId}/mock-interview/answer-draft", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "question": "你负责的题库生成链路是怎么设计的？",
                                  "messages": []
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", containsString("题库生成链路")));

        ArgumentCaptor<String> userPrompt = ArgumentCaptor.forClass(String.class);
        verify(llmClient).generate(anyString(), userPrompt.capture());
        assertThat(userPrompt.getValue())
                .contains("简历面试关注内容", "专业技能", "工作经历", "项目经历", "题库生成链路")
                .doesNotContain("清华大学", "国家奖学金", "优秀毕业生");
    }

    @Test
    void answerPromptGuidesOralFrameworkForGeneralTechnicalQuestions() throws Exception {
        String taskId = "task-1";
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generate(anyString(), anyString())).thenReturn("我会先给出结论，再结合项目说明 Redis 缓存一致性的处理方式。");

        mockMvc.perform(post("/api/tasks/{taskId}/mock-interview/answer-draft", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "question": "你怎么理解 Redis 缓存一致性？",
                                  "messages": [
                                    {"role": "AI", "content": "你怎么理解 Redis 缓存一致性？"}
                                  ]
                                }
                                """))
                .andExpect(status().isOk());

        ArgumentCaptor<String> systemPrompt = ArgumentCaptor.forClass(String.class);
        verify(llmClient).generate(systemPrompt.capture(), contains("Redis 缓存一致性"));

        assertThat(systemPrompt.getValue())
                .contains("先给结论")
                .contains("解释核心机制")
                .contains("结合自己的项目或简历说用法")
                .contains("补充坑点或边界")
                .contains("像真实面试里可以直接说出口")
                .contains("回答必须拆成 2 到 4 个短段落");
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
                        List.of("Sensitive file skipped: .env")
                )),
                Instant.now()
        );
    }

    private static TaskParseResultResponse projectOrderedParseResult(String taskId) {
        return new TaskParseResultResponse(
                taskId,
                new ResumeParseResponse(
                        "resume-project-order",
                        """
                                项目经历
                                订单系统项目，负责 Spring Boot 交易链路、Redis 缓存和事务一致性。
                                AI Agent 工具平台，负责工具调用编排、Prompt 模板和执行日志。

                                技能栈
                                Java, Spring Boot, Redis, MySQL
                                """
                ),
                null,
                List.of(),
                Instant.now()
        );
    }

    private static TaskParseResultResponse parseResultWithEducationAndAwards(String taskId) {
        return new TaskParseResultResponse(
                taskId,
                new ResumeParseResponse(
                        "resume-focus",
                        """
                                基本信息
                                张三，电话 13800000000

                                教育经历
                                清华大学 软件工程 本科 GPA 3.9

                                获奖经历
                                国家奖学金，优秀毕业生

                                专业技能
                                Java, Spring Boot, Redis, MySQL, RAG, Prompt 工程

                                工作经历
                                AI 应用开发实习，负责模型调用封装、提示词模板和异步任务状态管理。

                                项目经历
                                智能面试系统，负责题库生成链路、参考答案生成、JSON 结构化解析和兜底策略。
                                """
                ),
                null,
                List.of(new SourcePackageParseResponse(
                        "source-focus",
                        "interview-lens",
                        6,
                        0,
                        List.of("backend/src/main/java/com/interviewlens/service/impl/MockInterviewServiceImpl.java"),
                        List.of()
                )),
                Instant.now()
        );
    }

    private String insertTask() {
        String taskId = UUID.randomUUID().toString();
        InterviewTask task = new InterviewTask(taskId, "Mock session persistence", TargetRole.JAVA_BACKEND);
        task.setStatus(TaskStatus.READY);
        task.setProgress(100);
        interviewTaskMapper.insert(task);
        return taskId;
    }

    private String extractSessionId(String responseBody) throws Exception {
        return objectMapper.readTree(responseBody).path("data").path("id").asText();
    }
}
