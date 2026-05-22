package com.interviewlens.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "interview-lens.llm")
public record LlmProperties(String provider, String modelName, boolean streaming) {
}
