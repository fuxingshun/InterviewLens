package com.interviewlens.controller;

import com.interviewlens.common.api.ApiResponse;
import com.interviewlens.dto.response.InterviewReportResponse;
import com.interviewlens.service.ReportService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @PostMapping("/mock-sessions/{sessionId}/report/generate")
    public ApiResponse<InterviewReportResponse> generateReport(@PathVariable String sessionId) {
        return ApiResponse.ok(reportService.generateReport(sessionId));
    }

    @GetMapping("/mock-sessions/{sessionId}/report")
    public ApiResponse<InterviewReportResponse> getReport(@PathVariable String sessionId) {
        return ApiResponse.ok(reportService.getReport(sessionId));
    }
}
