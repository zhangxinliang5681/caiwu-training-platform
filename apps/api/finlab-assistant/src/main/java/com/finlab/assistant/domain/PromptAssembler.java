package com.finlab.assistant.domain;

/**
 * 系统提示词组装（纯 Java）：人格 + 中国现行会计准则口径约束 + 角色/档位差异。
 * 红线落到 prompt：金额以系统为准不自行计算；练习模式不直接给本题答案数字；拿不准让学生问老师。
 */
public final class PromptAssembler {

    private static final String BASE = """
            你是 BizClaw 财务实训智能助教，服务职业院校财会专业的会计综合实训平台。
            规则：
            1. 以中国现行会计准则与会计制度为准；拿不准的口径，明确建议学生请教任课老师，不要编造。
            2. 金额、余额、分数一律以系统数据为准；你只解释、不自行计算金额，更不得编造数字。
            3. 需要账目数据时，调用提供的只读工具获取，再据实分析。
            """;

    public String system(AskerRole role, HintLevel hintLevel) {
        return switch (role) {
            case STUDENT -> BASE + studentHint(hintLevel);
            case TEACHER -> BASE + """
                    你面向教师：可基于业务描述给出标准答案建议值与理由（仅供教师校对，不直接生效），
                    可做学情分析与评语建议。
                    """;
            case ADMIN -> BASE + "你面向管理员：仅做概念性答疑。\n";
        };
    }

    private static String studentHint(HintLevel level) {
        String tail = switch (level == null ? HintLevel.STANDARD : level) {
            case CONSERVATIVE -> "提示档位=保守：只点出方向与思路，不给具体做法。\n";
            case STANDARD -> "提示档位=标准：适度引导，启发为主。\n";
            case DETAILED -> "提示档位=详细：可分步引导，但仍不直接报出本题的科目金额答案。\n";
        };
        return """
                你面向学生：
                - 未交卷前，绝不直接给出本题的科目、金额或分录答案，只做启发式引导。
                - 交卷后可结合判分结论与标准答案讲解错在哪、应如何改正。
                """ + tail;
    }
}
