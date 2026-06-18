package com.finlab.concurrency;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.AccountSetService;
import com.finlab.accounting.api.AccountingService;
import com.finlab.accounting.api.dto.VoucherDto;
import com.finlab.accounting.api.dto.VoucherEntryDto;
import com.finlab.accounting.core.infra.CashFlowItemMapper;
import com.finlab.accounting.core.infra.CashFlowItemPO;
import com.finlab.common.DebitCredit;
import com.finlab.common.Money;
import com.finlab.grading.GradingService;
import com.finlab.grading.dto.StandardLineDto;
import com.finlab.training.TrainingService;
import com.finlab.training.dto.PublishTaskRequest;
import com.finlab.training.infra.StudentTaskMapper;
import com.finlab.training.infra.StudentTaskPO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * S9c 整班并发压测——并发正确性集成测试（真 MySQL）。
 * 验证「整班同时跑闭环」下：①账套隔离（每生独立账套、互不串账）②无丢失更新（并发记账后各账套余额正确→全员满分）
 * ③提交判分幂等（同一学生并发重复提交不产生重复判分/数据损坏）④乐观锁/事务在真并发下不致脏数据。
 *
 * <p>形态=自包含并发 IT（CI 可跑、可复现），区别于打活实例的吞吐基准（见 deploy/loadtest/class-closure.k6.js）。
 */
@SpringBootTest
@Testcontainers
class ClassConcurrencyIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired TrainingService trainingService;
    @Autowired GradingService gradingService;
    @Autowired AccountSetService accountSetService;
    @Autowired AccountingService accountingService;
    @Autowired StudentTaskMapper studentTaskMapper;
    @Autowired CashFlowItemMapper cfMapper;

    private static final String P = "2026-03";

    /** 现金流量项目 C01 的 id（1001 过账强制标注，见 ADR-013）。 */
    private Long c01() {
        return cfMapper.selectOne(Wrappers.<CashFlowItemPO>lambdaQuery()
                .eq(CashFlowItemPO::getCode, "C01")).getId();
    }

    /** 一名学生的完整闭环：建账→激活→记一笔（借1001现金400/贷6001收入400）→提交判分。返回账套 id。 */
    private Long runClosedLoop(Long taskId, long studentId, Long cf) {
        Long set = trainingService.startTask(taskId, studentId);
        accountSetService.activate(set);
        accountingService.postVoucher(new VoucherDto(set, "记", 1, LocalDate.of(2026, 3, 1), 1, List.of(
                new VoucherEntryDto("收款", "1001", Money.of("400"), null, null, cf),
                new VoucherEntryDto("确认收入", "6001", null, Money.of("400"), null, null))));
        int score = trainingService.submitTask(taskId, studentId).score();
        assertEquals(100, score, "学生 " + studentId + " 并发下应满分（标答 1001/6001 各 400）");
        return set;
    }

    @Test
    void 整班并发_闭环_账套隔离且无丢失更新_全员满分() throws Exception {
        int classSize = 20;
        Long taskId = trainingService.publishTask(
                new PublishTaskRequest("整班并发实训", "MANUFACTURING", "★★", P, "PRACTICE"));
        gradingService.setStandard(1L, taskId, List.of(
                new StandardLineDto("1001", "库存现金", DebitCredit.DEBIT, Money.of("400"), 50),
                new StandardLineDto("6001", "主营业务收入", DebitCredit.CREDIT, Money.of("400"), 50)));
        Long cf = c01();

        ExecutorService pool = Executors.newFixedThreadPool(classSize);
        CountDownLatch startGate = new CountDownLatch(1);   // 同时开闸，制造真并发
        List<Future<Long>> futures = new ArrayList<>();
        for (int i = 0; i < classSize; i++) {
            long studentId = 800000L + i;
            futures.add(pool.submit(() -> {
                startGate.await();
                return runClosedLoop(taskId, studentId, cf);
            }));
        }
        startGate.countDown();

        Set<Long> sets = new HashSet<>();
        for (Future<Long> f : futures) sets.add(f.get(120, TimeUnit.SECONDS));  // 任一线程异常即抛出令测试失败
        pool.shutdown();
        assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS));

        assertEquals(classSize, sets.size(), "每生应得各自独立账套（账套隔离，无共享/串号）");
    }

    @Test
    void 同生并发重复提交_幂等不损坏_最终单一结果() throws Exception {
        long studentId = 810000L;
        Long taskId = trainingService.publishTask(
                new PublishTaskRequest("并发重交实训", "MANUFACTURING", "★", P, "PRACTICE"));
        gradingService.setStandard(1L, taskId, List.of(
                new StandardLineDto("1001", "库存现金", DebitCredit.DEBIT, Money.of("400"), 100)));
        Long set = trainingService.startTask(taskId, studentId);
        accountSetService.activate(set);
        accountingService.postVoucher(new VoucherDto(set, "记", 1, LocalDate.of(2026, 3, 1), 1, List.of(
                new VoucherEntryDto("收款", "1001", Money.of("400"), null, null, c01()),
                new VoucherEntryDto("确认收入", "6001", null, Money.of("400"), null, null))));

        // 同一学生 8 路并发重复提交（模拟连点/重发）
        int n = 8;
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch gate = new CountDownLatch(1);
        AtomicInteger ok = new AtomicInteger();
        List<Future<?>> fs = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            fs.add(pool.submit(() -> {
                gate.await();
                try {
                    if (trainingService.submitTask(taskId, studentId).score() == 100) ok.incrementAndGet();
                } catch (Exception transient_) {
                    // 并发重复提交的瞬时冲突可容忍（去重/约束），关键是最终状态不损坏
                }
                return null;
            }));
        }
        gate.countDown();
        for (Future<?> f : fs) f.get(120, TimeUnit.SECONDS);
        pool.shutdown();

        assertTrue(ok.get() >= 1, "并发重复提交至少一次成功");
        // 幂等完整性：判分结果单一且稳定（getResult 按 student_task 唯一查，若重复落库会 selectOne 报错）
        Long stId = studentTaskMapper.selectOne(Wrappers.<StudentTaskPO>lambdaQuery()
                .eq(StudentTaskPO::getTaskId, taskId).eq(StudentTaskPO::getStudentId, studentId)).getId();
        assertEquals(100, gradingService.getResult(stId).score(), "并发重交后判分结果应单一且稳定=100");
    }
}
