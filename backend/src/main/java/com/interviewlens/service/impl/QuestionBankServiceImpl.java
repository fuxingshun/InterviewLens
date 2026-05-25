package com.interviewlens.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.interviewlens.dto.request.QuestionGenerateRequest;
import com.interviewlens.dto.response.QuestionBankGroupResponse;
import com.interviewlens.dto.response.QuestionBankItemResponse;
import com.interviewlens.dto.response.QuestionSummaryResponse;
import com.interviewlens.dto.response.ReferenceAnswerResponse;
import com.interviewlens.common.error.BusinessException;
import com.interviewlens.entity.ReferenceAnswer;
import com.interviewlens.mapper.ReferenceAnswerMapper;
import com.interviewlens.service.AnswerGenerationService;
import com.interviewlens.service.QuestionBankGenerationListener;
import com.interviewlens.service.QuestionBankService;
import com.interviewlens.service.QuestionGenerationService;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class QuestionBankServiceImpl implements QuestionBankService {

    private static final int MAX_FILL_ATTEMPTS = 4;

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
    public List<QuestionBankGroupResponse> generateQuestionBank(String taskId, QuestionGenerateRequest request) {
        return generateQuestionBank(taskId, request, QuestionBankGenerationListener.NOOP);
    }

    @Override
    public List<QuestionBankGroupResponse> generateQuestionBank(
            String taskId,
            QuestionGenerateRequest request,
            QuestionBankGenerationListener listener
    ) {
        int targetCount = request == null ? 3 : request.normalizedCount();
        QuestionBankGenerationListener safeListener = listener == null ? QuestionBankGenerationListener.NOOP : listener;
        List<String> existingQuestionIds = questionGenerationService.listQuestions(taskId, null, null, null).stream()
                .map(QuestionSummaryResponse::id)
                .toList();
        List<String> generatedQuestionIds = new ArrayList<>();

        safeListener.onStage("QUESTION_GENERATING", 10, "正在生成题目 0/" + targetCount, getQuestionBank(taskId));
        int attempts = 0;
        while (generatedQuestionIds.size() < targetCount && attempts < MAX_FILL_ATTEMPTS) {
            attempts++;
            int remainingCount = targetCount - generatedQuestionIds.size();
            List<String> beforeQuestionIds = questionGenerationService.listQuestions(taskId, null, null, null).stream()
                    .map(QuestionSummaryResponse::id)
                    .toList();

            try {
                questionGenerationService.generateQuestions(taskId, new QuestionGenerateRequest(remainingCount));
            } catch (BusinessException exception) {
                if (generatedQuestionIds.isEmpty()) {
                    throw exception;
                }
                break;
            }

            List<QuestionSummaryResponse> allQuestions = questionGenerationService.listQuestions(taskId, null, null, null);
            List<QuestionSummaryResponse> newQuestions = allQuestions.stream()
                    .filter(question -> !existingQuestionIds.contains(question.id()))
                    .filter(question -> !beforeQuestionIds.contains(question.id()))
                    .filter(question -> !generatedQuestionIds.contains(question.id()))
                    .toList();

            if (newQuestions.isEmpty()) {
                break;
            }

            for (QuestionSummaryResponse question : newQuestions) {
                if (generatedQuestionIds.size() >= targetCount) {
                    break;
                }
                generatedQuestionIds.add(question.id());
                safeListener.onQuestionSaved(
                        generatedQuestionIds.size(),
                        targetCount,
                        question,
                        getQuestionBank(taskId)
                );
                if (loadAnswer(question.id()) == null) {
                    safeListener.onStage(
                            "ANSWER_GENERATING",
                            answerProgress(generatedQuestionIds.size(), targetCount),
                            "正在生成第 " + generatedQuestionIds.size() + " 题参考答案",
                            getQuestionBank(taskId)
                    );
                    answerGenerationService.generateAnswer(question.id());
                }
                safeListener.onAnswerSaved(
                        generatedQuestionIds.size(),
                        targetCount,
                        question,
                        getQuestionBank(taskId)
                );
            }
        }

        List<QuestionBankGroupResponse> questionBank = getQuestionBank(taskId);
        if (generatedQuestionIds.size() < targetCount) {
            safeListener.onStage(
                    "PARTIAL_COMPLETED",
                    100,
                    "本轮计划生成 " + targetCount + " 道，实际新增 " + generatedQuestionIds.size() + " 道；模型可能返回不足或重复题，已保留可用结果。",
                    questionBank
            );
        } else {
            safeListener.onStage("COMPLETED", 100, "题目和参考答案生成完成", questionBank);
        }
        return questionBank;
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

    private static int answerProgress(int generatedCount, int targetCount) {
        if (targetCount <= 0) {
            return 90;
        }
        return Math.min(95, 20 + (int) Math.round((generatedCount - 0.5) * 70 / targetCount));
    }

}
