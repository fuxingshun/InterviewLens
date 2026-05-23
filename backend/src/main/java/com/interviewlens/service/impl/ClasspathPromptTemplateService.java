package com.interviewlens.service.impl;

import com.interviewlens.common.error.BusinessException;
import com.interviewlens.service.PromptTemplateService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

@Service
public class ClasspathPromptTemplateService implements PromptTemplateService {

    private final ResourceLoader resourceLoader;

    public ClasspathPromptTemplateService(ResourceLoader resourceLoader) {
        this.resourceLoader = resourceLoader;
    }

    @Override
    public String load(String templateName) {
        Resource resource = resourceLoader.getResource("classpath:prompts/" + templateName);
        try (var inputStream = resource.getInputStream()) {
            return StreamUtils.copyToString(inputStream, StandardCharsets.UTF_8).trim();
        } catch (IOException exception) {
            throw BusinessException.badRequest("Prompt template not found: " + templateName);
        }
    }
}
