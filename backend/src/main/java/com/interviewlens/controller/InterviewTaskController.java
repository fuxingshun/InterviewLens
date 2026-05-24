package com.interviewlens.controller;

import com.interviewlens.common.api.ApiResponse;
import com.interviewlens.dto.request.CreateTaskRequest;
import com.interviewlens.dto.response.InterviewTaskResponse;
import com.interviewlens.service.InterviewTaskService;
import com.interviewlens.service.ReportService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tasks")
public class InterviewTaskController {

    private final InterviewTaskService interviewTaskService;
    private final ReportService reportService;

    public InterviewTaskController(InterviewTaskService interviewTaskService, ReportService reportService) {
        this.interviewTaskService = interviewTaskService;
        this.reportService = reportService;
    }

    @PostMapping
    public ApiResponse<InterviewTaskResponse> createTask(@Valid @RequestBody CreateTaskRequest request) {
        return ApiResponse.ok(InterviewTaskResponse.from(interviewTaskService.createTask(request)));
    }

    @GetMapping
    public ApiResponse<List<InterviewTaskResponse>> listTasks(
            @RequestParam(defaultValue = "10") int limit
    ) {
        return ApiResponse.ok(interviewTaskService.listRecentTasks(limit).stream()
                .map(task -> InterviewTaskResponse.from(task, reportService.findLatestReportByTaskId(task.getId())))
                .toList());
    }

    @GetMapping("/{taskId}")
    public ApiResponse<InterviewTaskResponse> getTask(@PathVariable String taskId) {
        return ApiResponse.ok(InterviewTaskResponse.from(
                interviewTaskService.getTask(taskId),
                reportService.findLatestReportByTaskId(taskId)
        ));
    }
}
