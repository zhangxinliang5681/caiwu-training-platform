package com.finlab.accounting.api.event;

/** 记账完成领域事件：账簿/报表/判分等可监听（解耦，禁止反向依赖核心实现）。 */
public record VoucherPostedEvent(Long accountSetId, Long voucherId) {}
