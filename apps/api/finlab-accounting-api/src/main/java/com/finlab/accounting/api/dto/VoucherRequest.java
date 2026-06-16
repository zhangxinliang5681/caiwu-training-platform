package com.finlab.accounting.api.dto;

import java.time.LocalDate;
import java.util.List;

/** 记账凭证请求（账套 id 走路径，不在体内）。 */
public record VoucherRequest(String voucherWord, Integer voucherNo, LocalDate voucherDate,
                             int attachmentCount, List<VoucherEntryDto> entries) {}
