package com.finlab.audit;

import java.util.List;
import java.util.regex.Pattern;

/**
 * 请求路径 → 中文动作标签映射。按顺序匹配（method + path 正则），命中即返回；未命中返回"其他操作"。
 *
 * <p>纯静态规则表，无框架/DB 依赖，便于单测。新增写操作时在 {@link #RULES} 顶部按需补一行。
 */
final class AuditActions {

    private record Rule(String method, Pattern path, String label) {}

    /** 路径用前缀/正则匹配；`*` 段以 `[^/]+` 表示。顺序敏感：更具体的规则放前面。 */
    private static final List<Rule> RULES = List.of(
        rule("POST",   "/api/training/tasks",                   "发布实训任务"),
        rule("POST",   "/api/training/student-tasks/[^/]+/start",  "开始作答"),
        rule("POST",   "/api/training/student-tasks/[^/]+/submit", "提交判分"),
        rule("POST",   "/api/training/student-tasks/[^/]+/review", "复核改分"),
        rule("PUT",    "/api/grading/tasks/[^/]+/standard",     "维护标准答案"),
        rule("POST",   "/api/teaching/cases/[^/]+/publish",     "发布案例为任务"),
        rule("POST",   "/api/teaching/cases",                   "新建教学案例"),
        rule("PUT",    "/api/teaching/cases/[^/]+",             "修改教学案例"),
        rule("DELETE", "/api/teaching/cases/[^/]+",             "删除教学案例"),
        rule("PUT",    "/api/iam/users/[^/]+/posts",            "分配岗位"),
        rule("POST",   "/api/iam/users",                        "新建用户"),
        rule("POST",   "/api/account-sets/[^/]+/activate",      "激活账套"),
        rule("POST",   "/api/account-sets/[^/]+/vouchers",      "记账过账"),
        rule("POST",   "/api/account-sets",                     "建账"),
        rule("POST",   "/api/assistant/[^/]*conversations[^/]*", "AI 助教提问"),
        rule("POST",   "/api/assistant",                        "AI 助教提问")
    );

    private static Rule rule(String method, String pathRegex, String label) {
        return new Rule(method, Pattern.compile("^" + pathRegex + "/?$"), label);
    }

    /** 按 method + path 取动作标签，未命中返回"其他操作"。 */
    static String label(String method, String path) {
        for (Rule r : RULES) {
            if (r.method().equals(method) && r.path().matcher(path).matches()) {
                return r.label();
            }
        }
        return "其他操作";
    }

    private AuditActions() {}
}
