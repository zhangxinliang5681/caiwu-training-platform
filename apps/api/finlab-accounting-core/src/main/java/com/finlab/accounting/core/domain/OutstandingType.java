package com.finlab.accounting.core.domain;

/**
 * 未达账项四类（S5a 出纳实训白盒考点）。
 * 每类决定其金额在「银行存款余额调节表」的哪一方（企业方/银行方）以加/减方式调节：
 * <pre>
 *   企业日记账余额 + 银行已收企业未收 − 银行已付企业未付
 * = 银行对账单余额 + 企业已收银行未收 − 企业已付银行未付
 * </pre>
 * 类别由「未达记录的来源方 × 收付方向」确定性导出（见 {@link #classify}）。
 */
public enum OutstandingType {
    /** 企业已收、银行未收：调节【银行方】+（如企业已入账的收款，银行尚未到账）。 */
    COMPANY_RECEIVED_BANK_NOT(Side.BANK, +1),
    /** 企业已付、银行未付：调节【银行方】−（如企业已开出但银行尚未付讫的票据）。 */
    COMPANY_PAID_BANK_NOT(Side.BANK, -1),
    /** 银行已收、企业未收：调节【企业方】+（如银行代收的款项，企业尚未入账）。 */
    BANK_RECEIVED_COMPANY_NOT(Side.COMPANY, +1),
    /** 银行已付、企业未付：调节【企业方】−（如银行代扣的手续费/利息，企业尚未入账）。 */
    BANK_PAID_COMPANY_NOT(Side.COMPANY, -1);

    /** 调节表的一方；也用作未达记录的来源账簿（企业日记账 / 银行对账单）。 */
    public enum Side { COMPANY, BANK }

    private final Side side;
    private final int sign;

    OutstandingType(Side side, int sign) { this.side = side; this.sign = sign; }

    /** 该未达账项调节哪一方。 */
    public Side side() { return side; }
    /** 调节方向：+1 加项 / −1 减项。 */
    public int sign() { return sign; }

    /**
     * 由「来源账簿 × 收付方向」确定未达类别（确定性分类规则，白盒）。
     * 来源于企业日记账的未达 → 调节银行方；来源于银行对账单的未达 → 调节企业方。
     */
    public static OutstandingType classify(Side origin, ReceiptPayment direction) {
        return switch (origin) {
            case COMPANY -> direction == ReceiptPayment.RECEIPT ? COMPANY_RECEIVED_BANK_NOT : COMPANY_PAID_BANK_NOT;
            case BANK    -> direction == ReceiptPayment.RECEIPT ? BANK_RECEIVED_COMPANY_NOT : BANK_PAID_COMPANY_NOT;
        };
    }
}
