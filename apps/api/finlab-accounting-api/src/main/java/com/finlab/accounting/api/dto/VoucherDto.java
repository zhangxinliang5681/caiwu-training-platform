package com.finlab.accounting.api.dto;

import java.time.LocalDate;
import java.util.List;

/** 记账凭证 DTO。 */
public record VoucherDto(Long accountSetId, String voucherWord, Integer voucherNo,
                         LocalDate voucherDate, int attachmentCount, List<VoucherEntryDto> entries) {}
