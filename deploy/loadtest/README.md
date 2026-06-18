# 整班并发压测（S9c）

两层验证，互补：

| 层 | 工具 | 跑在哪 | 验什么 | 入 CI |
|----|------|--------|--------|-------|
| **并发正确性** | `ClassConcurrencyIT`（Testcontainers） | `mvn verify` / CI | 账套隔离、无丢失更新、提交判分幂等、真并发不脏数据 | ✅ |
| **吞吐/延迟基准** | `class-closure.k6.js`（k6） | 运维打活实例 | QPS、p95 延迟、错误率（整班规模在线） | ❌（按需） |

## 一、并发正确性（已入 CI，权威）

```bash
mvn -pl finlab-bootstrap -am verify -f apps/api/pom.xml \
    -Dspring-boot.repackage.skip=true -Dit.test=ClassConcurrencyIT
```

`apps/api/finlab-bootstrap/src/test/java/com/finlab/concurrency/ClassConcurrencyIT.java`：
- **整班并发闭环**：20 个学生线程同时开闸跑「建账→激活→记账→提交判分」，断言全员满分 + 各得独立账套（隔离、无串账、无丢失更新）。
- **同生并发重交幂等**：同一学生 8 路并发重复提交，断言不损坏、判分结果单一且稳定。

## 二、吞吐/延迟基准（k6，给运维）

需先起一个**实例**（勿压共享 8888，按 S8a/S10d 范式起隔离实例或在测试环境）：

```bash
# 安装 k6：https://k6.io/docs/get-started/installation/
k6 run -e BASE=http://localhost:8888 -e USER=student -e PASS=finlab123 \
       -e VUS=30 -e DURATION=2m deploy/loadtest/class-closure.k6.js
```

参数（环境变量）：`BASE` 后端地址 / `USER`+`PASS` 账号 / `VUS` 并发学生数（整班规模，如 30/50/80）/ `DURATION` 维持时长。

阈值（thresholds，超过即 k6 退出码非 0）：HTTP 错误率 <1%、登录 p95 <800ms、报表读 p95 <1s。

默认压**只读闭环**（登录→任务列表→账簿报表），安全可重复。

### 扩展到写路径（建账/记账/提交判分）

写路径压测需为每个并发账号预置**独立学生 + 独立账套**，否则并发写同一账套会锁冲突/串账（失真）。做法：
1. 批量建学生（IAM 种子/导入），每人各自 `startTask` 建账套；
2. k6 用 `-e USERS=<csv>` 或 SharedArray 轮转账号，每 VU 用各自账套调 `POST /api/account-sets/{setId}/vouchers` 与 `POST /api/training/tasks/{taskId}/submit`；
3. 注意 **EXAM 提交后账套锁定（S9b）**——压写路径用 PRACTICE 任务，或每轮换新账套。

> 真实容量目标（如"50 人同时记账 p95<1.5s"）由学院机房规格定，压测产出数字供扩容/调优依据。
