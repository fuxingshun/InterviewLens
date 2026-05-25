package com.interviewlens.service;

public interface QuestionBankMarkdownService {

    GeneratedQuestionBankMarkdown generateMarkdown(String taskId, int questionCount);
}
