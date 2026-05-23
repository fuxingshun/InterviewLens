package com.interviewlens.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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
@TestPropertySource(properties = "interview-lens.storage.root-path=target/test-storage/material-upload")
class MaterialUploadControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void cleanStorage() throws IOException {
        deleteRecursively(Path.of("target/test-storage/material-upload"));
    }

    @Test
    void createsTask() throws Exception {
        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "taskName": "Java backend interview",
                                  "targetRole": "JAVA_BACKEND"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").exists())
                .andExpect(jsonPath("$.data.taskName").value("Java backend interview"))
                .andExpect(jsonPath("$.data.targetRole").value("JAVA_BACKEND"))
                .andExpect(jsonPath("$.data.status").value("CREATED"))
                .andExpect(jsonPath("$.data.progress").value(0));
    }

    @Test
    void uploadsResumeAndListsMaterials() throws Exception {
        String taskId = createTask();
        MockMultipartFile resume = new MockMultipartFile(
                "file",
                "resume.pdf",
                MediaType.APPLICATION_PDF_VALUE,
                "%PDF-1.4\nsample resume".getBytes()
        );

        mockMvc.perform(multipart("/api/tasks/{taskId}/materials", taskId)
                        .file(resume)
                        .param("fileType", "RESUME"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").exists())
                .andExpect(jsonPath("$.data.taskId").value(taskId))
                .andExpect(jsonPath("$.data.fileType").value("RESUME"))
                .andExpect(jsonPath("$.data.originalName").value("resume.pdf"))
                .andExpect(jsonPath("$.data.fileSize").value(22))
                .andExpect(jsonPath("$.data.contentType").value(MediaType.APPLICATION_PDF_VALUE))
                .andExpect(jsonPath("$.data.parseStatus").value("PENDING"))
                .andExpect(jsonPath("$.data.checksum").exists());

        mockMvc.perform(get("/api/tasks/{taskId}/materials", taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].fileType").value("RESUME"))
                .andExpect(jsonPath("$.data[0].originalName").value("resume.pdf"));
    }

    @Test
    void rejectsNonZipSourcePackage() throws Exception {
        String taskId = createTask();
        MockMultipartFile source = new MockMultipartFile(
                "file",
                "source.rar",
                MediaType.APPLICATION_OCTET_STREAM_VALUE,
                "not a zip".getBytes()
        );

        mockMvc.perform(multipart("/api/tasks/{taskId}/materials", taskId)
                        .file(source)
                        .param("fileType", "SOURCE_ZIP"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message", containsString("zip")));
    }

    @Test
    void rejectsSourcePackageWithInvalidZipHeader() throws Exception {
        String taskId = createTask();
        MockMultipartFile source = new MockMultipartFile(
                "file",
                "source.zip",
                "application/zip",
                "not a real zip".getBytes()
        );

        mockMvc.perform(multipart("/api/tasks/{taskId}/materials", taskId)
                        .file(source)
                        .param("fileType", "SOURCE_ZIP"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message", containsString("zip file header")));
    }

    private String createTask() throws Exception {
        String response = mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "taskName": "Java backend interview",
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
}
