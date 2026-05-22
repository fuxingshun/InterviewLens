package com.interviewlens.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "interview-lens.storage")
public record StorageProperties(String rootPath) {
}
