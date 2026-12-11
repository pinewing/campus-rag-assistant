package com.school.rag.model;

import java.time.LocalDateTime;

/** 作答记录，对应 t_submission。 */
public class Submission {

    private Long id;
    private Long paperId;
    private Long userId;
    private String answers;
    private Integer score;
    private String detail;
    private Integer needManual;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPaperId() { return paperId; }
    public void setPaperId(Long paperId) { this.paperId = paperId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getAnswers() { return answers; }
    public void setAnswers(String answers) { this.answers = answers; }
    public Integer getScore() { return score; }
    public void setScore(Integer score) { this.score = score; }
    public String getDetail() { return detail; }
    public void setDetail(String detail) { this.detail = detail; }
    public Integer getNeedManual() { return needManual; }
    public void setNeedManual(Integer needManual) { this.needManual = needManual; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}