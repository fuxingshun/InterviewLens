package com.interviewlens.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "interview-lens.storage.root-path=target/test-storage/material-parse")
class MaterialParseControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void cleanStorage() throws IOException {
        deleteRecursively(Path.of("target/test-storage/material-parse"));
    }

    @Test
    void startsParseAsAsyncTaskAndExposesProgress() throws Exception {
        String taskId = createTask();
        upload(taskId, "RESUME", new MockMultipartFile(
                "file",
                "resume.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "Java backend developer with Redis and Spring Boot experience".getBytes(StandardCharsets.UTF_8)
        ));

        mockMvc.perform(post("/api/tasks/{taskId}/parse", taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.taskId").value(taskId))
                .andExpect(jsonPath("$.data.status").value("PARSING"));

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                mockMvc.perform(get("/api/tasks/{taskId}/parse-progress", taskId))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.status").value("READY"))
                        .andExpect(jsonPath("$.data.progress").value(100))
        );
    }

    @Test
    void acceptsJdTextAndIncludesItInParseResult() throws Exception {
        String taskId = createTask();
        upload(taskId, "RESUME", new MockMultipartFile(
                "file",
                "resume.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "Java backend developer with Redis and Spring Boot experience".getBytes(StandardCharsets.UTF_8)
        ));

        mockMvc.perform(post("/api/tasks/{taskId}/materials/jd-text", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "jdText": "负责 Spring Boot 服务开发，要求熟悉 Redis 缓存和接口限流。"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fileType").value("JD"))
                .andExpect(jsonPath("$.data.originalName").value("jd-text.txt"));

        mockMvc.perform(post("/api/tasks/{taskId}/parse", taskId))
                .andExpect(status().isOk());

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                mockMvc.perform(get("/api/tasks/{taskId}/parse-result", taskId))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.jd.rawText", containsString("Redis 缓存")))
        );
    }

    @Test
    void parsesUploadedResumeAndSourcePackage() throws Exception {
        String taskId = createTask();
        upload(taskId, "RESUME", new MockMultipartFile(
                "file",
                "resume.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "Java backend developer with Redis and Spring Boot experience".getBytes(StandardCharsets.UTF_8)
        ));
        upload(taskId, "SOURCE_ZIP", new MockMultipartFile(
                "file",
                "source.zip",
                "application/zip",
                zipBytes(
                        entry("pom.xml", "<artifactId>demo-service</artifactId>"),
                        entry("src/main/java/com/demo/UserController.java", "class UserController {}"),
                        entry("node_modules/left-pad/index.js", "ignored"),
                        entry(".env", "SECRET=hidden")
                )
        ));

        mockMvc.perform(post("/api/tasks/{taskId}/parse", taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.taskId").value(taskId))
                .andExpect(jsonPath("$.data.status").value("PARSING"));

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                mockMvc.perform(get("/api/tasks/{taskId}/parse-result", taskId))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.success").value(true))
                        .andExpect(jsonPath("$.data.taskId").value(taskId))
                        .andExpect(jsonPath("$.data.resume.rawText", containsString("Redis")))
                        .andExpect(jsonPath("$.data.sourcePackages[0].projectName").value("source"))
                        .andExpect(jsonPath("$.data.sourcePackages[0].includedFileCount").value(2))
                        .andExpect(jsonPath("$.data.sourcePackages[0].skippedFileCount").value(2))
                        .andExpect(jsonPath("$.data.sourcePackages[0].directoryEntries", hasItem("pom.xml")))
                        .andExpect(jsonPath("$.data.sourcePackages[0].riskItems", hasItem("Sensitive file skipped: .env")))
        );

        mockMvc.perform(get("/api/tasks/{taskId}/parse-result", taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.resume.rawText", containsString("Redis")))
                .andExpect(jsonPath("$.data.sourcePackages[0].projectName").value("source"))
                .andExpect(jsonPath("$.data.sourcePackages[0].includedFileCount").value(2))
                .andExpect(jsonPath("$.data.sourcePackages[0].skippedFileCount").value(2))
                .andExpect(jsonPath("$.data.sourcePackages[0].directoryEntries", hasItem("pom.xml")))
                .andExpect(jsonPath("$.data.sourcePackages[0].riskItems", hasItem("Sensitive file skipped: .env")));

        mockMvc.perform(get("/api/tasks/{taskId}/parse-result", taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.resume.rawText", containsString("Spring Boot")));
    }

    @Test
    void rejectsZipSlipDuringSourcePackageParse() throws Exception {
        String taskId = createTask();
        upload(taskId, "RESUME", new MockMultipartFile(
                "file",
                "resume.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "Java backend developer".getBytes(StandardCharsets.UTF_8)
        ));
        upload(taskId, "SOURCE_ZIP", new MockMultipartFile(
                "file",
                "source.zip",
                "application/zip",
                zipBytes(entry("../evil.txt", "should not escape"))
        ));

        mockMvc.perform(post("/api/tasks/{taskId}/parse", taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PARSING"));

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                mockMvc.perform(get("/api/tasks/{taskId}/parse-progress", taskId))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.status").value("FAILED"))
                        .andExpect(jsonPath("$.data.errorMessage", containsString("Unsafe zip entry")))
        );
    }

    private String createTask() throws Exception {
        String response = mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "taskName": "Parse task",
                                  "targetRole": "JAVA_BACKEND"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode root = objectMapper.readTree(response);
        return root.path("data").path("id").asText();
    }

    private void upload(String taskId, String fileType, MockMultipartFile file) throws Exception {
        mockMvc.perform(multipart("/api/tasks/{taskId}/materials", taskId)
                        .file(file)
                        .param("fileType", fileType))
                .andExpect(status().isOk());
    }

    private static ZipEntryContent entry(String name, String content) {
        return new ZipEntryContent(name, content);
    }

    private static byte[] zipBytes(ZipEntryContent... entries) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zipOutput = new ZipOutputStream(output, StandardCharsets.UTF_8)) {
            for (ZipEntryContent entry : entries) {
                zipOutput.putNextEntry(new ZipEntry(entry.name()));
                zipOutput.write(entry.content().getBytes(StandardCharsets.UTF_8));
                zipOutput.closeEntry();
            }
        }
        return output.toByteArray();
    }

    private static void deleteRecursively(Path path) throws IOException {
        if (!Files.exists(path)) {
            return;
        }
        try (var stream = Files.walk(path)) {
            for (Path current : stream.sorted((left, right) -> right.compareTo(left)).toList()) {
                Files.deleteIfExists(current);
            }
        }
    }

    private record ZipEntryContent(String name, String content) {
    }
}
