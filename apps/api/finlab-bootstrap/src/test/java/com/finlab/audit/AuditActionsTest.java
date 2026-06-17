package com.finlab.audit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 路径→动作标签映射单测（纯 Java，毫秒级，无 Spring）。 */
class AuditActionsTest {

    @Test
    void 命中各类写操作() {
        assertEquals("发布实训任务", AuditActions.label("POST", "/api/training/tasks"));
        assertEquals("提交判分", AuditActions.label("POST", "/api/training/student-tasks/5/submit"));
        assertEquals("复核改分", AuditActions.label("POST", "/api/training/student-tasks/5/review"));
        assertEquals("维护标准答案", AuditActions.label("PUT", "/api/grading/tasks/3/standard"));
        assertEquals("新建教学案例", AuditActions.label("POST", "/api/teaching/cases"));
        assertEquals("发布案例为任务", AuditActions.label("POST", "/api/teaching/cases/2/publish"));
        assertEquals("分配岗位", AuditActions.label("PUT", "/api/iam/users/9/posts"));
        assertEquals("新建用户", AuditActions.label("POST", "/api/iam/users"));
        assertEquals("建账", AuditActions.label("POST", "/api/account-sets"));
        assertEquals("记账过账", AuditActions.label("POST", "/api/account-sets/7/vouchers"));
    }

    @Test
    void method不匹配或路径未知回退其他操作() {
        assertEquals("其他操作", AuditActions.label("DELETE", "/api/account-sets"));
        assertEquals("其他操作", AuditActions.label("POST", "/api/unknown/thing"));
    }

    @Test
    void 更具体规则优先于前缀规则() {
        // /api/teaching/cases/2/publish 必须命中"发布"，不能被"新建案例"误吞
        assertEquals("发布案例为任务", AuditActions.label("POST", "/api/teaching/cases/2/publish"));
        // 带尾斜杠也命中
        assertEquals("发布实训任务", AuditActions.label("POST", "/api/training/tasks/"));
    }
}
