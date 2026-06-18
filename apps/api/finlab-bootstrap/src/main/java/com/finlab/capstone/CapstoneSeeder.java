package com.finlab.capstone;

import com.finlab.capstone.CapstoneService.BusinessEventDto;
import com.finlab.capstone.CapstoneService.CreateComprehensiveCaseRequest;
import com.finlab.common.DebitCredit;
import com.finlab.common.Money;
import com.finlab.grading.dto.StandardLineDto;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * S8b 综合案例种子（系统预置标准行业业务包）。
 *
 * <p><b>仅在显式开启时运行</b>：`finlab.capstone.seed-on-startup=true`（或 env FINLAB_CAPSTONE_SEED_ON_STARTUP）。
 * 默认关闭——避免在 @SpringBootTest（dev profile）里给共享 teaching 表插案例、污染并发会话的 IT 计数断言。
 * 真实 dev/prod 启动时开启即幂等预置。教师可在此基础上新增/编辑（S8b-3）。
 *
 * <p>预置「工业企业整月综合实训（品种法）」：期初 银行存款 500000 / 原材料 100000 / 实收资本 600000；
 * 8 笔业务（采购→领料→工资→制造费用归集结转→完工入库→销售→结转成本）。会计标准答案=期末科目余额。
 */
@Component
@ConditionalOnProperty(name = "finlab.capstone.seed-on-startup", havingValue = "true")
@Order(100)
public class CapstoneSeeder implements ApplicationRunner {

    private static final String SEED_KEY = "IND-VARIETY-2026-06";
    private static final String SEED_KEY_COMMERCE = "COM-RETAIL-2026-06";

    private final CapstoneService capstoneService;

    public CapstoneSeeder(CapstoneService capstoneService) {
        this.capstoneService = capstoneService;
    }

    @Override
    public void run(ApplicationArguments args) {
        seedManufacturing();
        seedCommerce();
    }

    /** 工业企业整月综合实训（品种法，MANUFACTURING）。 */
    private void seedManufacturing() {
        if (capstoneService.findBySeedKey(SEED_KEY) != null) return; // 幂等

        List<StandardLineDto> std = List.of(
                new StandardLineDto("1002", "银行存款", DebitCredit.DEBIT, Money.of("696000"), 20),
                new StandardLineDto("1403", "原材料", DebitCredit.DEBIT, Money.of("50000"), 10),
                new StandardLineDto("2221", "应交税费", DebitCredit.CREDIT, Money.of("26000"), 15),
                new StandardLineDto("2211", "应付职工薪酬", DebitCredit.CREDIT, Money.of("80000"), 10),
                new StandardLineDto("6001", "主营业务收入", DebitCredit.CREDIT, Money.of("400000"), 20),
                new StandardLineDto("6401", "主营业务成本", DebitCredit.DEBIT, Money.of("360000"), 15),
                new StandardLineDto("4001", "实收资本", DebitCredit.CREDIT, Money.of("600000"), 10));

        List<BusinessEventDto> events = List.of(
                ev(1, "2026-06-03", "采购入库单", "采购原材料一批，价款 200000 元，增值税进项税额 26000 元，款项以银行存款支付", "226000"),
                ev(2, "2026-06-08", "领料单", "生产领用原材料 250000 元", "250000"),
                ev(3, "2026-06-20", "工资分配表", "分配生产工人工资 80000 元（计入应付职工薪酬）", "80000"),
                ev(4, "2026-06-25", "付款凭证", "以银行存款支付车间制造费用 30000 元", "30000"),
                ev(5, "2026-06-30", "费用分配表", "结转制造费用至生产成本 30000 元", "30000"),
                ev(6, "2026-06-30", "产成品入库单", "本月完工产品全部入库，结转生产成本 360000 元（无在产品）", "360000"),
                ev(7, "2026-06-28", "销售发票", "销售产品一批，售价 400000 元，增值税销项税额 52000 元，款项收存银行", "452000"),
                ev(8, "2026-06-30", "结转成本", "结转已销产品销售成本 360000 元", "360000"));

        capstoneService.createComprehensiveCase(new CreateComprehensiveCaseRequest(
                "工业企业整月综合实训（品种法）", "MANUFACTURING", "★★★", "2026-06", "PRACTICE",
                "期初：银行存款 500000、原材料 100000、实收资本 600000。据下列 8 笔业务建账→记账→出报表（→S8b-2 纳税申报+财务分析）。",
                50, 25, 25, std, events, SEED_KEY));
    }

    /**
     * 商业企业整月综合实训（进销存，COMMERCE）。期初 银行存款 200000 / 实收资本 200000；4 笔业务
     * （采购商品→销售商品→结转成本→销售费用）。期末试算平衡：借方 356500=贷方 356500（含进销项轧差 销项19500−进项13000=贷 6500）。
     */
    private void seedCommerce() {
        if (capstoneService.findBySeedKey(SEED_KEY_COMMERCE) != null) return; // 幂等

        List<StandardLineDto> std = List.of(
                new StandardLineDto("1002", "银行存款", DebitCredit.DEBIT, Money.of("251500"), 20),
                new StandardLineDto("1405", "库存商品", DebitCredit.DEBIT, Money.of("30000"), 15),
                new StandardLineDto("2221", "应交税费", DebitCredit.CREDIT, Money.of("6500"), 15),
                new StandardLineDto("6001", "主营业务收入", DebitCredit.CREDIT, Money.of("150000"), 20),
                new StandardLineDto("6401", "主营业务成本", DebitCredit.DEBIT, Money.of("70000"), 15),
                new StandardLineDto("6601", "销售费用", DebitCredit.DEBIT, Money.of("5000"), 5),
                new StandardLineDto("4001", "实收资本", DebitCredit.CREDIT, Money.of("200000"), 10));

        List<BusinessEventDto> events = List.of(
                ev(1, "2026-06-05", "采购入库单", "采购商品一批，价款 100000 元，增值税进项税额 13000 元，款项以银行存款支付", "113000"),
                ev(2, "2026-06-12", "销售发票", "销售商品一批，售价 150000 元，增值税销项税额 19500 元，款项收存银行", "169500"),
                ev(3, "2026-06-28", "结转成本", "结转已销商品销售成本 70000 元（借 主营业务成本 / 贷 库存商品）", "70000"),
                ev(4, "2026-06-30", "付款凭证", "以银行存款支付本月销售费用 5000 元", "5000"));

        capstoneService.createComprehensiveCase(new CreateComprehensiveCaseRequest(
                "商业企业整月综合实训（进销存）", "COMMERCE", "★★", "2026-06", "PRACTICE",
                "期初：银行存款 200000、实收资本 200000。据下列 4 笔购销业务建账→记账→出报表（→纳税申报+财务分析）。",
                50, 25, 25, std, events, SEED_KEY_COMMERCE));
    }

    private static BusinessEventDto ev(int seq, String date, String docType, String summary, String amount) {
        return new BusinessEventDto(seq, date, docType, summary, new BigDecimal(amount), null);
    }
}
