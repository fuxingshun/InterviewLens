package com.interviewlens.service;

import com.interviewlens.dto.response.TaskParseResultResponse;
import com.interviewlens.dto.response.TaskProgressResponse;

public interface MaterialParseService {

    TaskProgressResponse startParseTask(String taskId);

    TaskProgressResponse getParseProgress(String taskId);

    TaskParseResultResponse getParseResult(String taskId);
}
