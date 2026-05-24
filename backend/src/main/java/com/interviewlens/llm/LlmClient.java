package com.interviewlens.llm;

public interface LlmClient {

    String generate(String systemPrompt, String userPrompt);

    String generateJson(String systemPrompt, String userPrompt);
}
