package com.interviewlens.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.interviewlens.dto.response.ResumeParseResponse;
import com.interviewlens.dto.response.SourcePackageParseResponse;
import com.interviewlens.dto.response.TaskParseResultResponse;
import com.interviewlens.llm.LlmClient;
import com.interviewlens.service.MaterialParseService;
import java.time.Instant;
import java.util.List;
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

    @MockitoBean
    private MaterialParseService materialParseService;

    @MockitoBean
    private LlmClient llmClient;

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

    private static TaskParseResultResponse parseResult(String taskId) {
        return new TaskParseResultResponse(
                taskId,
                new ResumeParseResponse(
                        "resume-1",
                        "候选人有 Java 后端经验，做过 Spring Boot Redis 秒杀系统，负责库存扣减、接口限流和性能优化。"
                ),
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
}
