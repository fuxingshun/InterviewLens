package com.interviewlens.controller;

import com.interviewlens.common.api.ApiResponse;
import com.interviewlens.dto.response.TaskParseResultResponse;
import com.interviewlens.service.MaterialParseService;
import java.io.IOException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tasks/{taskId}")
public class MaterialParseController {

    private final MaterialParseService materialParseService;

    public MaterialParseController(MaterialParseService materialParseService) {
        this.materialParseService = materialParseService;
    }

    @PostMapping("/parse")
    public ApiResponse<TaskParseResultResponse> parseTask(@PathVariable String taskId) throws IOException {
        return ApiResponse.ok(materialParseService.parseTask(taskId));
    }

    @GetMapping("/parse-result")
    public ApiResponse<TaskParseResultResponse> getParseResult(@PathVariable String taskId) {
        return ApiResponse.ok(materialParseService.getParseResult(taskId));
    }
}
