package com.finlab.assistant.tools;

import com.finlab.assistant.domain.AssistantTool;
import com.finlab.assistant.spi.LlmToolSpec;

import java.util.List;
import java.util.Set;

/** 工具规格目录：把 AssistantPolicy 白名单（枚举）翻译成模型可见的 {@link LlmToolSpec}（name=枚举名，便于引擎按名匹配）。 */
public final class AssistantToolCatalog {

    private AssistantToolCatalog() {}

    private static final String NO_ARG = "{\"type\":\"object\",\"properties\":{}}";

    /** 按白名单构造本回合可用的工具规格列表（顺序稳定）。 */
    public static List<LlmToolSpec> specsFor(Set<AssistantTool> whitelist) {
        return whitelist.stream()
                .sorted()                       // 枚举声明序，稳定
                .map(AssistantToolCatalog::spec)
                .toList();
    }

    public static LlmToolSpec spec(AssistantTool tool) {
        return switch (tool) {
            case TRIAL_BALANCE -> new LlmToolSpec("TRIAL_BALANCE",
                    "读取当前账套科目余额表（试算平衡）：各科目期初/发生/期末及借贷合计。", NO_ARG);
            case SUBSIDIARY_LEDGER -> new LlmToolSpec("SUBSIDIARY_LEDGER",
                    "读取某科目的明细账（逐笔含余额）。需提供科目编码 accountCode。",
                    "{\"type\":\"object\",\"properties\":{\"accountCode\":{\"type\":\"string\",\"description\":\"科目编码，如 1001\"}},\"required\":[\"accountCode\"]}");
            case CHART_OF_ACCOUNTS -> new LlmToolSpec("CHART_OF_ACCOUNTS",
                    "读取当前账套科目表（编码/名称/要素/方向）。", NO_ARG);
            case GRADING_FINDINGS -> new LlmToolSpec("GRADING_FINDINGS",
                    "读取本次作答的判分结论（逐科目对/错及错误定位，不含标准答案数字）。未判分则无结果。", NO_ARG);
            case STANDARD_ANSWER -> new LlmToolSpec("STANDARD_ANSWER",
                    "读取本题标准答案（各科目应在方向与期末余额）。仅交卷后/教师可用。", NO_ARG);
        };
    }
}
