package com.finlab.tax.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;

/** 企业所得税申报作答逐环节答值持久化对象。 */
@TableName("cit_submission_answer")
public class CitSubmissionAnswerPO {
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
