package com.finlab.accounting.core.domain;

/** 出纳收付方向：对银行存款（货币资金）的增减。收=增加(借方)，付=减少(贷方)。企业日记账与银行对账单均用此视角。 */
public enum ReceiptPayment { RECEIPT, PAYMENT }
