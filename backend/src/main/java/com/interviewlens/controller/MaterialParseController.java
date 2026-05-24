package com.interviewlens.controller;

import com.interviewlens.common.api.ApiResponse;
import com.interviewlens.dto.response.TaskParseResultResponse;
import com.interviewlens.dto.response.TaskProgressResponse;
import com.interviewlens.service.MaterialParseService;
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
    public ApiResponse<TaskProgressResponse> parseTask(@PathVariable String taskId) {
        return ApiResponse.ok(materialParseService.startParseTask(taskId));
    }

    @GetMapping("/parse-progress")
    public ApiResponse<TaskProgressResponse> getParseProgress(@PathVariable String taskId) {
        return ApiResponse.ok(materialParseService.getParseProgress(taskId));
    }

    @GetMapping("/parse-result")
    public ApiResponse<TaskParseResultResponse> getParseResult(@PathVariable String taskId) {
        return ApiResponse.ok(materialParseService.getParseResult(taskId));
    }
}
