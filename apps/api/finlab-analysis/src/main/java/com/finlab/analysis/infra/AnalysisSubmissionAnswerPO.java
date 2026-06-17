package com.finlab.analysis.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;

/** 财务分析作答逐比率答值持久化对象（line_key=比率键，见 FinancialRatio）。 */
@TableName("analysis_submission_answer")
public class AnalysisSubmissionAnswerPO {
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
