package com.interviewlens.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.Instant;

@TableName("answer_records")
public class AnswerRecord {

    @TableId(type = IdType.INPUT)
    private String id;
    private String sessionId;
    private String questionId;
    private String questionText;
    private String userAnswer;
    private String aiFollowUp;
    private Integer scoreTotal;
    private String scoreJson;
    private String improvementAdvice;
    private String betterAnswer;
    private Instant createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }
    public String getQuestionId() { return questionId; }
    public void setQuestionId(String questionId) { this.questionId = questionId; }
    public String getQuestionText() { return questionText; }
    public void setQuestionText(String questionText) { this.questionText = questionText; }
    public String getUserAnswer() { return userAnswer; }
    public void setUserAnswer(String userAnswer) { this.userAnswer = userAnswer; }
    public String getAiFollowUp() { return aiFollowUp; }
    public void setAiFollowUp(String aiFollowUp) { this.aiFollowUp = aiFollowUp; }
    public Integer getScoreTotal() { return scoreTotal; }
    public void setScoreTotal(Integer scoreTotal) { this.scoreTotal = scoreTotal; }
    public String getScoreJson() { return scoreJson; }
    public void setScoreJson(String scoreJson) { this.scoreJson = scoreJson; }
    public String getImprovementAdvice() { return improvementAdvice; }
    public void setImprovementAdvice(String improvementAdvice) { this.improvementAdvice = improvementAdvice; }
    public String getBetterAnswer() { return betterAnswer; }
    public void setBetterAnswer(String betterAnswer) { this.betterAnswer = betterAnswer; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
