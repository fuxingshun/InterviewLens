package com.interviewlens.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.Instant;

@TableName("reference_answers")
public class ReferenceAnswer {

    @TableId(type = IdType.INPUT)
    private String id;
    private String questionId;
    private String answerType;
    private String directAnswer;
    private String detailAnswer;
    private String projectRelation;
    private String caveats;
    private Instant createdAt;
    private Instant updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getQuestionId() { return questionId; }
    public void setQuestionId(String questionId) { this.questionId = questionId; }
    public String getAnswerType() { return answerType; }
    public void setAnswerType(String answerType) { this.answerType = answerType; }
    public String getDirectAnswer() { return directAnswer; }
    public void setDirectAnswer(String directAnswer) { this.directAnswer = directAnswer; }
    public String getDetailAnswer() { return detailAnswer; }
    public void setDetailAnswer(String detailAnswer) { this.detailAnswer = detailAnswer; }
    public String getProjectRelation() { return projectRelation; }
    public void setProjectRelation(String projectRelation) { this.projectRelation = projectRelation; }
    public String getCaveats() { return caveats; }
    public void setCaveats(String caveats) { this.caveats = caveats; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
