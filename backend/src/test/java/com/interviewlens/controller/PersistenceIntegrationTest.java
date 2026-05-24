package com.interviewlens.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.sql.Timestamp;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "interview-lens.storage.root-path=target/test-storage/persistence")
class PersistenceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanStorage() throws Exception {
        deleteRecursively(Path.of("target/test-storage/persistence"));
    }

    @Test
    void taskAndMaterialMetadataAreStoredInDatabase() throws Exception {
        String taskId = createTask("Persistent Java task");
        upload(taskId, "RESUME", new MockMultipartFile(
                "file",
                "resume.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "Java backend developer".getBytes(StandardCharsets.UTF_8)
        ));

        Integer taskCount = jdbcTemplate.queryForObject(
                "select count(*) from interview_tasks where id = ? and status = ?",
                Integer.class,
                taskId,
                "UPLOADED"
        );
        Integer materialCount = jdbcTemplate.queryForObject(
                "select count(*) from material_files where task_id = ? and file_type = ? and parse_status = ?",
                Integer.class,
                taskId,
                "RESUME",
                "PENDING"
        );

        assertThat(taskCount).isEqualTo(1);
        assertThat(materialCount).isEqualTo(1);
    }

    @Test
    void listsRecentTasksForHomeEntry() throws Exception {
        String olderTaskId = createTask("Older home task");
        Thread.sleep(5);
        String newerTaskId = createTask("Newer home task");
        insertCompletedReport(newerTaskId, "latest-session", "latest-report", 82);

        String response = mockMvc.perform(get("/api/tasks")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode data = objectMapper.readTree(response).path("data");

        assertThat(data).anySatisfy(task -> assertThat(task.path("id").asText()).isEqualTo(newerTaskId));
        assertThat(data).anySatisfy(task -> assertThat(task.path("id").asText()).isEqualTo(olderTaskId));
        assertThat(data.get(0).path("taskName").asText()).isEqualTo("Newer home task");
        assertThat(data.get(0).path("latestReportId").asText()).isEqualTo("latest-report");
        assertThat(data.get(0).path("latestReportSessionId").asText()).isEqualTo("latest-session");
        assertThat(data.get(0).path("latestReportScore").asInt()).isEqualTo(82);
    }

    @Test
    void parseResultIsStoredAndLoadedFromDatabase() throws Exception {
        String taskId = createTask("Persistent parse task");
        upload(taskId, "RESUME", new MockMultipartFile(
                "file",
                "resume.txt",
                MediaType.TEXT_PLAIN_VALUE,
                """
                        Education
                        Software Engineering Bachelor

                        Work Experience
                        Java backend developer responsible for transaction stability.

                        Project Experience
                        Spring Boot Redis flash sale system, responsible for stock deduction and rate limiting.

                        Skills
                        Java, Spring Boot, Redis
                        """.getBytes(StandardCharsets.UTF_8)
        ));
        upload(taskId, "SOURCE_ZIP", new MockMultipartFile(
                "file",
                "source.zip",
                "application/zip",
                zipBytes("pom.xml", "<artifactId>demo</artifactId>")
        ));

        mockMvc.perform(post("/api/tasks/{taskId}/parse", taskId))
                .andExpect(status().isOk());

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            Integer readyTaskCount = jdbcTemplate.queryForObject(
                    "select count(*) from interview_tasks where id = ? and status = ? and progress = ?",
                    Integer.class,
                    taskId,
                    "READY",
                    100
            );
            assertThat(readyTaskCount).isEqualTo(1);
        });

        Integer resumeProfileCount = jdbcTemplate.queryForObject(
                "select count(*) from resume_profiles where task_id = ?",
                Integer.class,
                taskId
        );
        Integer sourcePackageCount = jdbcTemplate.queryForObject(
                "select count(*) from source_packages where task_id = ?",
                Integer.class,
                taskId
        );

        assertThat(resumeProfileCount).isEqualTo(1);
        assertThat(sourcePackageCount).isEqualTo(1);

        String response = mockMvc.perform(get("/api/tasks/{taskId}/parse-result", taskId))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode data = objectMapper.readTree(response).path("data");

        assertThat(data.path("resume").path("rawText").asText()).contains("Spring Boot");
        assertThat(data.path("sourcePackages").get(0).path("directoryEntries").get(0).asText()).isEqualTo("pom.xml");

        String structuredJson = jdbcTemplate.queryForObject(
                "select structured_json from resume_profiles where task_id = ?",
                String.class,
                taskId
        );
        JsonNode outline = objectMapper.readTree(structuredJson);
        assertThat(outline.path("sections").get(0).path("sectionType").asText()).isEqualTo("EDUCATION");
        assertThat(outline.path("sections").get(1).path("sectionType").asText()).isEqualTo("WORK_EXPERIENCE");
        assertThat(outline.path("sections").get(2).path("sectionType").asText()).isEqualTo("PROJECT_EXPERIENCE");
        assertThat(outline.path("sections").get(2).path("order").asInt()).isEqualTo(3);
        assertThat(outline.path("sections").get(1).path("items").get(0).path("experienceOrder").asInt()).isEqualTo(1);
        assertThat(outline.path("sections").get(1).path("items").get(0).path("resumeSectionOrder").asInt()).isEqualTo(2);
        assertThat(outline.path("sections").get(2).path("items").get(0).path("projectOrder").asInt()).isEqualTo(1);
        assertThat(outline.path("sections").get(2).path("items").get(0).path("resumeSectionOrder").asInt()).isEqualTo(3);
    }

    private String createTask(String taskName) throws Exception {
        String response = mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "taskName": "%s",
                                  "targetRole": "JAVA_BACKEND"
                                }
                                """.formatted(taskName)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(response).path("data").path("id").asText();
    }

    private void upload(String taskId, String fileType, MockMultipartFile file) throws Exception {
        mockMvc.perform(multipart("/api/tasks/{taskId}/materials", taskId)
                        .file(file)
                        .param("fileType", fileType))
                .andExpect(status().isOk());
    }

    private void insertCompletedReport(String taskId, String sessionId, String reportId, int score) {
        Timestamp now = Timestamp.from(Instant.parse("2026-05-24T10:00:00Z"));
        jdbcTemplate.update("""
                        insert into mock_sessions(id, task_id, user_id, status, current_question_id, started_at, ended_at)
                        values (?, ?, null, 'COMPLETED', null, ?, ?)
                        """,
                sessionId,
                taskId,
                now,
                now
        );
        jdbcTemplate.update("""
                        insert into interview_reports(
                            id,
                            task_id,
                            session_id,
                            overall_score,
                            dimension_scores_json,
                            high_risk_questions_json,
                            weakness_summary,
                            review_plan,
                            report_markdown,
                            created_at
                        )
                        values (?, ?, ?, ?, '[]', '[]', 'weakness', 'plan', '# report', ?)
                        """,
                reportId,
                taskId,
                sessionId,
                score,
                now
        );
    }

    private static byte[] zipBytes(String entryName, String content) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zipOutput = new ZipOutputStream(output, StandardCharsets.UTF_8)) {
            zipOutput.putNextEntry(new ZipEntry(entryName));
            zipOutput.write(content.getBytes(StandardCharsets.UTF_8));
            zipOutput.closeEntry();
        }
        return output.toByteArray();
    }

    private static void deleteRecursively(Path path) throws Exception {
        if (!Files.exists(path)) {
            return;
        }
        try (var stream = Files.walk(path)) {
            for (Path current : stream.sorted((left, right) -> right.compareTo(left)).toList()) {
                Files.deleteIfExists(current);
            }
        }
    }
}
