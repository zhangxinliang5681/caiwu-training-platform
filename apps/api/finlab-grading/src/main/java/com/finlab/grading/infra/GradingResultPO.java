package com.finlab.grading.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.time.LocalDateTime;

/** 判分结果表头持久化对象。student_task_id 唯一 → 重判覆盖。 */
@TableName("grading_result")
public class GradingResultPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long studentTaskId;
    private Long taskId;
    private Long studentId;
    private Long accountSetId;
    private Integer score;
    private Integer totalWeight;
    private Integer earnedWeight;
    private Integer reviewedScore;
    private Long reviewerId;
    private String reviewComment;
    private LocalDateTime reviewedAt;
    private LocalDateTime gradedAt;
    @Version
    private Long version;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getStudentTaskId() { return studentTaskId; }
    public void setStudentTaskId(Long studentTaskId) { this.studentTaskId = studentTaskId; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }
    public Long getAccountSetId() { return accountSetId; }
    public void setAccountSetId(Long accountSetId) { this.accountSetId = accountSetId; }
    public Integer getScore() { return score; }
    public void setScore(Integer score) { this.score = score; }
    public Integer getTotalWeight() { return totalWeight; }
    public void setTotalWeight(Integer totalWeight) { this.totalWeight = totalWeight; }
    public Integer getEarnedWeight() { return earnedWeight; }
    public void setEarnedWeight(Integer earnedWeight) { this.earnedWeight = earnedWeight; }
    public Integer getReviewedScore() { return reviewedScore; }
    public void setReviewedScore(Integer reviewedScore) { this.reviewedScore = reviewedScore; }
    public Long getReviewerId() { return reviewerId; }
    public void setReviewerId(Long reviewerId) { this.reviewerId = reviewerId; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public LocalDateTime getGradedAt() { return gradedAt; }
    public void setGradedAt(LocalDateTime gradedAt) { this.gradedAt = gradedAt; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}
