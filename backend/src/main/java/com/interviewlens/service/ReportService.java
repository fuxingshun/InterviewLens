package com.interviewlens.service;

import com.interviewlens.dto.response.InterviewReportResponse;
import com.interviewlens.entity.InterviewReport;
import java.util.Optional;

public interface ReportService {

    InterviewReportResponse generateReport(String sessionId);

    InterviewReportResponse getReport(String sessionId);

    Optional<InterviewReport> findLatestReportByTaskId(String taskId);
}
