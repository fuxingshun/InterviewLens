package com.interviewlens.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interviewlens.dto.response.ResumeParseResponse;
import com.interviewlens.dto.response.SourcePackageParseResponse;
import com.interviewlens.dto.response.TaskParseResultResponse;
import com.interviewlens.entity.InterviewQuestion;
import com.interviewlens.entity.ReferenceAnswer;
import com.interviewlens.llm.LlmClient;
import com.interviewlens.mapper.InterviewQuestionMapper;
import com.interviewlens.mapper.ReferenceAnswerMapper;
import com.interviewlens.service.MaterialParseService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class QuestionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private InterviewQuestionMapper interviewQuestionMapper;

    @Autowired
    private ReferenceAnswerMapper referenceAnswerMapper;

    @MockitoBean
    private MaterialParseService materialParseService;

    @MockitoBean
    private LlmClient llmClient;

    @BeforeEach
    void cleanTables() {
        referenceAnswerMapper.delete(null);
        interviewQuestionMapper.delete(null);
    }

    @Test
    void generatesStructuredQuestionsAndStoresThem() throws Exception {
        String taskId = "task-question-generate";
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generateJson(contains("结构化面试题库"), contains("Spring Boot Redis 秒杀系统")))
                .thenReturn("""
                        {
                          "questions": [
                            {
                              "title": "秒杀库存一致性",
                              "questionText": "你在秒杀系统中如何保证 Redis 扣减库存和数据库订单的一致性？",
                              "questionType": "PROJECT",
                              "difficulty": "ADVANCED",
                              "sourceBasis": "SOURCE_CODE",
                              "competencyPoints": ["并发控制", "事务边界"],
                              "followUpDirections": ["超卖如何处理", "失败补偿怎么做"],
                              "priority": "P0",
                              "sourceOrder": 2
                            },
                            {
                              "title": "项目职责介绍",
                              "questionText": "请按简历顺序介绍你在这个项目中的职责和产出。",
                              "questionType": "RESUME_DEEP_DIVE",
                              "difficulty": "MEDIUM",
                              "sourceBasis": "RESUME",
                              "competencyPoints": ["项目表达", "职责真实性"],
                              "followUpDirections": ["你本人负责哪部分"],
                              "priority": "P1",
                              "sourceOrder": 1
                            }
                          ]
                        }
                        """);

        String response = mockMvc.perform(post("/api/tasks/{taskId}/questions/generate", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "count": 3
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].questionText", containsString("Redis 扣减库存")))
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode data = objectMapper.readTree(response).path("data");
        assertThat(data).hasSize(2);
        Integer storedCount = jdbcTemplate.queryForObject(
                "select count(*) from interview_questions where task_id = ?",
                Integer.class,
                taskId
        );
        assertThat(storedCount).isEqualTo(2);
    }

    @Test
    void listsQuestionsBySourceOrder() throws Exception {
        String taskId = "task-list";
        insertQuestion("q-later", taskId, "后面的项目", "PROJECT", 3);
        insertQuestion("q-first", taskId, "靠前的经历", "RESUME_DEEP_DIVE", 1);

        mockMvc.perform(get("/api/tasks/{taskId}/questions", taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value("q-first"))
                .andExpect(jsonPath("$.data[1].id").value("q-later"));
    }

    @Test
    void appendsQuestionsAfterExistingQuestionSet() throws Exception {
        String taskId = "task-append";
        insertQuestion("q-existing", taskId, "已有项目职责", "PROJECT", 1);
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generateJson(anyString(), anyString()))
                .thenReturn("""
                        {
                          "questions": [
                            {
                              "title": "缓存失效策略",
                              "questionText": "你在秒杀系统中如何处理缓存失效和数据库回源压力？",
                              "questionType": "CACHE",
                              "difficulty": "MEDIUM",
                              "sourceBasis": "RESUME",
                              "competencyPoints": ["缓存策略"],
                              "followUpDirections": ["热点 key 如何处理"],
                              "priority": "P1",
                              "sourceOrder": 1
                            }
                          ]
                        }
                        """);

        mockMvc.perform(post("/api/tasks/{taskId}/questions/generate", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "count": 3
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value("q-existing"))
                .andExpect(jsonPath("$.data[1].title").value("缓存失效策略"))
                .andExpect(jsonPath("$.data[1].sourceOrder").value(2));

        ArgumentCaptor<String> userPrompt = ArgumentCaptor.forClass(String.class);
        verify(llmClient).generateJson(anyString(), userPrompt.capture());
        assertThat(userPrompt.getValue()).contains("已有题库", "已有项目职责", "小批次追加生成");
    }

    @Test
    void generatesQuestionBankWithAnswers() throws Exception {
        String taskId = "task-question-bank";
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generateJson(anyString(), anyString()))
                .thenReturn("""
                        {
                          "questions": [
                            {
                              "title": "Java 动态代理",
                              "questionText": "你简历中提到动态代理，能结合项目说说在哪里用到了吗？",
                              "questionType": "JAVA_BASIC",
                              "difficulty": "MEDIUM",
                              "sourceBasis": "RESUME",
                              "competencyPoints": ["动态代理", "项目关联"],
                              "followUpDirections": ["JDK 代理和 CGLIB 区别"],
                              "priority": "P0",
                              "sourceOrder": 1
                            }
                          ]
                        }
                        """)
                .thenReturn("""
                        {
                          "answerType": "TECHNICAL",
                          "directAnswer": "我会先说明动态代理的作用，再结合项目里的限流注解或统一拦截场景说明如何横向扩展能力。",
                          "detailAnswer": "动态代理适合在不侵入业务代码的情况下增加横切逻辑，例如限流、日志、鉴权和监控。",
                          "projectRelation": "对应项目中接口限流和通用拦截能力。",
                          "caveats": "不要只背概念，需要说清代理对象、拦截点和业务收益。"
                        }
                        """);

        mockMvc.perform(post("/api/tasks/{taskId}/question-bank/generate", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "count": 3
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].groupKey").value("RESUME_ORDER"))
                .andExpect(jsonPath("$.data[0].items[0].question.title").value("Java 动态代理"))
                .andExpect(jsonPath("$.data[0].items[0].answer.directAnswer", containsString("动态代理")));

        Integer answerCount = jdbcTemplate.queryForObject(
                "select count(*) from reference_answers",
                Integer.class
        );
        assertThat(answerCount).isEqualTo(1);
        verify(llmClient, times(2)).generateJson(anyString(), anyString());
    }

    @Test
    void repairsInvalidAnswerJsonDuringQuestionBankGeneration() throws Exception {
        String taskId = "task-question-bank-answer-repair";
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generateJson(anyString(), anyString()))
                .thenReturn("""
                        {
                          "questions": [
                            {
                              "title": "接口限流设计",
                              "questionText": "你在项目里如何设计接口限流？",
                              "questionType": "PROJECT",
                              "difficulty": "MEDIUM",
                              "sourceBasis": "RESUME",
                              "competencyPoints": ["限流设计"],
                              "followUpDirections": ["阈值如何确定"],
                              "priority": "P0",
                              "sourceOrder": 1
                            }
                          ]
                        }
                        """)
                .thenReturn("这里是一段解释，不是 JSON。")
                .thenReturn("""
                        {
                          "answerType": "TECHNICAL",
                          "directAnswer": "我会先说明限流目标，再结合项目中的注解、拦截器和 Redis 计数说明具体实现。",
                          "detailAnswer": "限流需要明确限流维度、窗口算法、降级策略和监控指标。",
                          "projectRelation": "对应秒杀系统中保护下单接口和模型调用接口的场景。",
                          "caveats": "不要只说用了限流组件，要说明为什么这样设阈值。"
                        }
                        """);

        mockMvc.perform(post("/api/tasks/{taskId}/question-bank/generate", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].items[0].answer.directAnswer", containsString("限流目标")));

        verify(llmClient, times(3)).generateJson(anyString(), anyString());
    }

    @Test
    void fallsBackToPlainTextAnswerWhenAnswerJsonRepairStillFails() throws Exception {
        String taskId = "task-question-bank-answer-fallback";
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generateJson(anyString(), anyString()))
                .thenReturn("""
                        {
                          "questions": [
                            {
                              "title": "Redis 库存扣减",
                              "questionText": "你在秒杀项目里如何保证 Redis 库存扣减的正确性？",
                              "questionType": "CACHE",
                              "difficulty": "ADVANCED",
                              "sourceBasis": "RESUME",
                              "competencyPoints": ["Redis", "并发一致性"],
                              "followUpDirections": ["失败补偿怎么做"],
                              "priority": "P0",
                              "sourceOrder": 1
                            }
                          ]
                        }
                        """)
                .thenReturn("我会先说明使用 Lua 脚本保证库存扣减的原子性，再说明订单落库失败后的补偿策略。")
                .thenReturn("参考答案：可以从 Redis 原子扣减、数据库最终一致性、失败补偿和幂等控制几个角度回答。");

        mockMvc.perform(post("/api/tasks/{taskId}/question-bank/generate", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].items[0].answer.directAnswer", containsString("Redis 原子扣减")))
                .andExpect(jsonPath("$.data[0].items[0].answer.caveats", containsString("模型未返回标准 JSON")));

        verify(llmClient, times(3)).generateJson(anyString(), anyString());
        Integer answerCount = jdbcTemplate.queryForObject(
                "select count(*) from reference_answers",
                Integer.class
        );
        assertThat(answerCount).isEqualTo(1);
    }

    @Test
    void unwrapsJsonStringAnswerContent() throws Exception {
        String taskId = "task-answer-json-string";
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generateJson(anyString(), anyString()))
                .thenReturn("""
                        {
                          "questions": [
                            {
                              "title": "门面和策略模式",
                              "questionText": "你如何用门面模式和策略模式提升代码扩展性？",
                              "questionType": "PROJECT",
                              "difficulty": "MEDIUM",
                              "sourceBasis": "RESUME",
                              "competencyPoints": ["设计模式"],
                              "followUpDirections": ["新增模式时如何扩展"],
                              "priority": "P1",
                              "sourceOrder": 1
                            }
                          ]
                        }
                        """)
                .thenReturn("""
                        "{\"answerType\":\"MIXED\",\"directAnswer\":\"在项目里我会用门面模式统一对外入口，把模型选择、提示词组装和代码生成流程封装起来；策略模式负责不同生成模式的差异化处理。这样新增模式时主要新增策略实现，不需要改动主流程。\",\"detailAnswer\":\"\",\"projectRelation\":\"\",\"caveats\":\"\"}"
                        """);

        mockMvc.perform(post("/api/tasks/{taskId}/question-bank/generate", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].items[0].answer.directAnswer", containsString("门面模式统一对外入口")))
                .andExpect(jsonPath("$.data[0].items[0].answer.directAnswer").value(org.hamcrest.Matchers.not(containsString("answerType"))));

        verify(llmClient, times(2)).generateJson(anyString(), anyString());
    }

    @Test
    void cleansStoredJsonShellAnswerWhenListingQuestionBank() throws Exception {
        String taskId = "task-stored-json";
        insertQuestion("q-stored-json", taskId, "门面和策略模式", "PROJECT", 1);

        ReferenceAnswer answer = new ReferenceAnswer();
        answer.setId("answer-stored-json");
        answer.setQuestionId("q-stored-json");
        answer.setAnswerType("MIXED");
        answer.setDirectAnswer("""
                {"answerType":"MIXED","directAnswer":"我在项目里会用门面模式统一对外入口，把模型选择和生成流程收敛起来；策略模式负责不同生成模式的差异处理，这样新增模式时主要新增策略实现。","detailAnswer":"","projectRelation":"","caveats":""}
                """);
        answer.setDetailAnswer("");
        answer.setProjectRelation("");
        answer.setCaveats("");
        answer.setCreatedAt(Instant.now());
        answer.setUpdatedAt(Instant.now());
        referenceAnswerMapper.insert(answer);

        mockMvc.perform(get("/api/tasks/{taskId}/question-bank", taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].items[0].answer.directAnswer", containsString("门面模式统一对外入口")))
                .andExpect(jsonPath("$.data[0].items[0].answer.directAnswer").value(org.hamcrest.Matchers.not(containsString("answerType"))));
    }

    @Test
    void cleansStoredTruncationMarkerWhenListingQuestionBank() throws Exception {
        String taskId = "task-stored-truncated";
        insertQuestion("q-stored-truncated", taskId, "项目职责", "PROJECT", 1);

        ReferenceAnswer answer = new ReferenceAnswer();
        answer.setId("answer-stored-truncated");
        answer.setQuestionId("q-stored-truncated");
        answer.setAnswerType("MIXED");
        answer.setDirectAnswer("我主要负责接口限流和订单链路稳定性，先明确限流目标，再通过注解和拦截器统一处理。\n[内容已截断]");
        answer.setDetailAnswer("");
        answer.setProjectRelation("");
        answer.setCaveats("");
        answer.setCreatedAt(Instant.now());
        answer.setUpdatedAt(Instant.now());
        referenceAnswerMapper.insert(answer);

        mockMvc.perform(get("/api/tasks/{taskId}/question-bank", taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].items[0].answer.directAnswer", containsString("接口限流")))
                .andExpect(jsonPath("$.data[0].items[0].answer.directAnswer").value(org.hamcrest.Matchers.not(containsString("内容已截断"))));
    }

    @Test
    void returnsQuestionDetailWithGeneratedAnswer() throws Exception {
        String taskId = "task-detail";
        insertQuestion("q-detail", taskId, "秒杀库存一致性", "PROJECT", 1);
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generateJson(anyString(), contains("秒杀库存一致性")))
                .thenReturn("""
                        {
                          "answerType": "TECHNICAL",
                          "directAnswer": "我会先说明 Redis 预扣库存，再用订单落库和失败补偿保证最终一致性。",
                          "detailAnswer": "详细版本会解释 Lua、幂等、事务消息和补偿任务。",
                          "projectRelation": "对应秒杀系统中的库存扣减和下单链路。",
                          "caveats": "不要只说加锁，要说明失败路径。"
                        }
                        """);

        mockMvc.perform(post("/api/questions/{questionId}/answer/generate", "q-detail"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.directAnswer", containsString("Redis 预扣库存")));

        mockMvc.perform(get("/api/questions/{questionId}", "q-detail"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.question.id").value("q-detail"))
                .andExpect(jsonPath("$.data.answer.projectRelation", containsString("库存扣减")));
    }

    @Test
    void retriesOnceWhenQuestionOutputDoesNotContainJson() throws Exception {
        String taskId = "task-retry-json";
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generateJson(anyString(), anyString()))
                .thenReturn("我将为你生成一组面试题，但这里不是 JSON。")
                .thenReturn("""
                        {
                          "questions": [
                            {
                              "title": "秒杀链路限流",
                              "questionText": "你在秒杀系统里如何设计接口限流？",
                              "questionType": "PROJECT",
                              "difficulty": "MEDIUM",
                              "sourceBasis": "RESUME",
                              "competencyPoints": ["限流策略"],
                              "followUpDirections": ["限流阈值怎么定"],
                              "priority": "P0",
                              "sourceOrder": 1
                            }
                          ]
                        }
                        """);

        mockMvc.perform(post("/api/tasks/{taskId}/questions/generate", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("秒杀链路限流"));

        verify(llmClient, times(2)).generateJson(anyString(), anyString());
        Integer storedCount = jdbcTemplate.queryForObject(
                "select count(*) from interview_questions where task_id = ?",
                Integer.class,
                taskId
        );
        assertThat(storedCount).isEqualTo(1);
    }

    @Test
    void rejectsInvalidStructuredQuestionOutputAfterRetry() throws Exception {
        String taskId = "task-invalid-json";
        when(materialParseService.getParseResult(taskId)).thenReturn(parseResult(taskId));
        when(llmClient.generateJson(anyString(), anyString()))
                .thenReturn("not json")
                .thenReturn("still not json");

        mockMvc.perform(post("/api/tasks/{taskId}/questions/generate", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message", containsString("题库 JSON")));
    }

    private void insertQuestion(String id, String taskId, String title, String questionType, int sourceOrder) {
        InterviewQuestion question = new InterviewQuestion();
        question.setId(id);
        question.setTaskId(taskId);
        question.setTitle(title);
        question.setQuestionText(title + "？");
        question.setQuestionType(questionType);
        question.setDifficulty("MEDIUM");
        question.setSourceBasis("RESUME");
        question.setCompetencyPointsJson("[\"表达结构\"]");
        question.setFollowUpDirectionsJson("[\"继续追问细节\"]");
        question.setPriority("P1");
        question.setStatus("READY");
        question.setSourceOrder(sourceOrder);
        question.setCreatedAt(Instant.now().plusSeconds(sourceOrder));
        interviewQuestionMapper.insert(question);
    }

    private static TaskParseResultResponse parseResult(String taskId) {
        return new TaskParseResultResponse(
                taskId,
                new ResumeParseResponse(
                        "resume-1",
                        """
                                项目经历
                                Spring Boot Redis 秒杀系统，负责库存扣减、接口限流和订单链路稳定性。

                                技能栈
                                Java, Spring Boot, Redis, MySQL
                                """
                ),
                null,
                List.of(new SourcePackageParseResponse(
                        UUID.randomUUID().toString(),
                        "flash-sale",
                        4,
                        1,
                        List.of("pom.xml", "src/main/java/com/demo/OrderService.java"),
                        List.of("Sensitive file skipped: .env")
                )),
                Instant.now()
        );
    }
}
