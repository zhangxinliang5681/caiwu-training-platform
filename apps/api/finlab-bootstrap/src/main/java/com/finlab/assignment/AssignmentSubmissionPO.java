package com.finlab.assignment;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 域作业学生作答（成绩册）持久化对象。得分不存此表，由编排器按账套+期间读各域引擎实时取。 */
@TableName("assignment_submission")
public class AssignmentSubmissionPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long assignmentId;
    private Long studentId;
    private Long accountSetId;
    private Long domainTaskId;
    private String status;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getAssignmentId() { return assignmentId; }
    public void setAssignmentId(Long assignmentId) { this.assignmentId = assignmentId; }
    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }
    public Long getAccountSetId() { return accountSetId; }
    public void setAccountSetId(Long accountSetId) { this.accountSetId = accountSetId; }
    public Long getDomainTaskId() { return domainTaskId; }
    public void setDomainTaskId(Long domainTaskId) { this.domainTaskId = domainTaskId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
