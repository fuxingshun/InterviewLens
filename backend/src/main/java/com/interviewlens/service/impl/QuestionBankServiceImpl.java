package com.interviewlens.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.interviewlens.dto.request.QuestionGenerateRequest;
import com.interviewlens.dto.response.QuestionBankGroupResponse;
import com.interviewlens.dto.response.QuestionBankItemResponse;
import com.interviewlens.dto.response.QuestionSummaryResponse;
import com.interviewlens.dto.response.ReferenceAnswerResponse;
import com.interviewlens.entity.ReferenceAnswer;
import com.interviewlens.mapper.ReferenceAnswerMapper;
import com.interviewlens.service.AnswerGenerationService;
import com.interviewlens.service.QuestionBankService;
import com.interviewlens.service.QuestionGenerationService;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QuestionBankServiceImpl implements QuestionBankService {

    private final QuestionGenerationService questionGenerationService;
    private final AnswerGenerationService answerGenerationService;
    private final ReferenceAnswerMapper referenceAnswerMapper;

    public QuestionBankServiceImpl(
            QuestionGenerationService questionGenerationService,
            AnswerGenerationService answerGenerationService,
            ReferenceAnswerMapper referenceAnswerMapper
    ) {
        this.questionGenerationService = questionGenerationService;
        this.answerGenerationService = answerGenerationService;
        this.referenceAnswerMapper = referenceAnswerMapper;
    }

    @Override
    @Transactional
    public List<QuestionBankGroupResponse> generateQuestionBank(String taskId, QuestionGenerateRequest request) {
        List<String> existingQuestionIds = questionGenerationService.listQuestions(taskId, null, null, null).stream()
                .map(QuestionSummaryResponse::id)
                .toList();
        List<QuestionSummaryResponse> questions = questionGenerationService.generateQuestions(taskId, request);
        for (QuestionSummaryResponse question : questions) {
            if (!existingQuestionIds.contains(question.id()) && loadAnswer(question.id()) == null) {
                answerGenerationService.generateAnswer(question.id());
            }
        }
        return getQuestionBank(taskId);
    }

    @Override
    public List<QuestionBankGroupResponse> getQuestionBank(String taskId) {
        List<QuestionSummaryResponse> questions = questionGenerationService.listQuestions(taskId, null, null, null);
        if (questions.isEmpty()) {
            return List.of();
        }
        List<QuestionBankItemResponse> items = questions.stream()
                .map(question -> new QuestionBankItemResponse(question, ReferenceAnswerResponse.from(loadAnswer(question.id()))))
                .toList();
        return List.of(new QuestionBankGroupResponse("RESUME_ORDER", "", items));
    }

    private ReferenceAnswer loadAnswer(String questionId) {
        return referenceAnswerMapper.selectOne(new LambdaQueryWrapper<ReferenceAnswer>()
                .eq(ReferenceAnswer::getQuestionId, questionId)
                .orderByDesc(ReferenceAnswer::getUpdatedAt)
                .last("limit 1"));
    }

}
