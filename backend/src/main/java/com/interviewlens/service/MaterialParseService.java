package com.interviewlens.service;

import com.interviewlens.dto.response.TaskParseResultResponse;
import java.io.IOException;

public interface MaterialParseService {

    TaskParseResultResponse parseTask(String taskId) throws IOException;

    TaskParseResultResponse getParseResult(String taskId);
}
