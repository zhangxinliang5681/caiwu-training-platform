package com.finlab.accounting.core.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;

/** 分步法作答逐项答值持久化对象（S6f）。 */
@TableName("step_cost_submission_answer")
public class StepCostSubmissionAnswerPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long submissionId;
    private String lineKey;
    private BigDecimal lineValue;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSubmissionId() { return submissionId; }
    public void setSubmissionId(Long submissionId) { this.submissionId = submissionId; }
    public String getLineKey() { return lineKey; }
    public void setLineKey(String lineKey) { this.lineKey = lineKey; }
    public BigDecimal getLineValue() { return lineValue; }
    public void setLineValue(BigDecimal lineValue) { this.lineValue = lineValue; }
}
