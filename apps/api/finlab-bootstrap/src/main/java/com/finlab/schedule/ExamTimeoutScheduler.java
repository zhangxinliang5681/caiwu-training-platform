package com.finlab.schedule;

import com.finlab.common.CurrentContext;
import com.finlab.training.TrainingService;
import com.finlab.training.TrainingService.ExpiredExam;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 考核超时硬截止扫描（S9b-3 防作弊）。定时找出超时仍 IN_PROGRESS 的考核作答，
 * 经 {@code TrainingService} 代理逐条自动交卷判分（内部 EXAM 判分后锁账套，postVoucher 即被拦截），
 * 补齐 S9b-2「前端倒计时自动交」对绕过前端者无效的缺口。
 *
 * <p>调 submitTask 走 {@code trainingService} 代理（非自调用），每条独立事务；单条失败不阻塞其余（旁路）。
 * 后台线程无请求上下文，按各作答 tenantId/studentId 设 {@link CurrentContext} 再调，避免误租户。
 *
 * <p>由 {@code finlab.training.exam-sweep.enabled=true} 开启（application.yml 配，@SpringBootTest 默认不开，
 * 避免定时器在并发 IT 中触发——承 CapstoneSeeder 同类教训）。
 */
@Component
@ConditionalOnProperty(name = "finlab.training.exam-sweep.enabled", havingValue = "true")
public class ExamTimeoutScheduler {

    private static final Logger log = LoggerFactory.getLogger(ExamTimeoutScheduler.class);

    private final TrainingService trainingService;

    public ExamTimeoutScheduler(TrainingService trainingService) {
        this.trainingService = trainingService;
    }

    @Scheduled(fixedDelayString = "${finlab.training.exam-sweep.interval-ms:60000}")
    public void sweep() {
        List<ExpiredExam> expired;
        try {
            expired = trainingService.findExpiredExamAnswers();
        } catch (Exception e) {
            log.warn("考核超时扫描查询失败（旁路，不影响主流程）", e);
            return;
        }
        for (ExpiredExam e : expired) {
            try {
                CurrentContext.set(new CurrentContext.Ctx(e.studentId(), e.tenantId(), null, null));
                trainingService.submitTask(e.taskId(), e.studentId());
                log.info("考核超时自动交卷：task={} student={} tenant={}", e.taskId(), e.studentId(), e.tenantId());
            } catch (Exception ex) {
                log.warn("考核超时自动交卷失败 task={} student={}（跳过）", e.taskId(), e.studentId(), ex);
            } finally {
                CurrentContext.clear();
            }
        }
    }
}
