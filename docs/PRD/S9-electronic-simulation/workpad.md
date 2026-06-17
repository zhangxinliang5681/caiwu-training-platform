# S9 workpad（中断续跑）

> 记录当前卡在第几步，下次会话读此续跑。

## 当前状态：S9a 报表导出 — 实现中

- [x] 步1 grill-me 立项（Q1 切分 导出→防作弊→压测→界面→部署；Q2 后端 POI xlsx 无 PDF；Q3 全套 6 报表；Q4 单报表+全套打包两端）→ spec.md
- [ ] 步7 后端 TDD：bootstrap 加 POI 依赖 → com.finlab.report（ReportExportService+Controller）→ ReportExportServiceTest（POI 回读）→ mvn test
- [ ] 步4 前端：各报表页+工作区导出按钮（裸 fetch blob 下载）→ pnpm build
- [ ] 步10 E2E：导出触发下载（按需隔离实跑）
- [ ] 步12 Act：task-history + ADR-019 + project-memory + ubiquitous-language §9

## 关键约束备忘
- POI 依赖只进 bootstrap；accounting-core 零改、ArchUnit 零 churn。
- 金额数值单元格 doubleValue() 仅展示序列化（非计算，不违红线）+ #,##0.00 格式。
- 共享后端 8888（finlab.jar，运行中，schema 至 V27）；重启需协调，避免单方重启（守 ADR-017/018 教训）。导出纯读侧无迁移，后端逻辑由单测覆盖即可，E2E 走隔离实例。
- 并发：其他会话可能并行；回写记忆前重读，编号/Flyway 版本顺延。

## 子切片 backlog
S9b 防作弊加固 / S9c 整班并发压测 / S9d 仿用友金蝶界面 / S9e 部署上线。
S9a-2：成绩统计 + 判分结果导出。
</content>
