# S9 电算化仿真 + 交付打磨 — PRD

> 路线图第四阶段（收官切片）。grill-me 立项，逐子切片走 CLAUDE.md §4 的 12 步。
> 决策人：学院教务/专业带头人 + 任课教师。立项日期：2026-06-17。

## 0. 切分与排序（grill-me Q1 拍板）

S9 原范围捆了 5 件性质迥异的交付物，拆成子切片逐个真实跑通（承 S6/S7/S8 范式）：

| 子切片 | 名称 | 性质 | 顺序 |
|--------|------|------|------|
| **S9a** | 报表导出 | 后端+前端具体特性（最具体、能端到端验收） | 1 ✅ 进行中 |
| S9b | 防作弊加固 | 部分已在考核模式落地，补齐 | 2 |
| S9c | 整班并发压测 | 验证活动（非功能），出压测脚本+报告 | 3 |
| S9d | 仿用友/金蝶界面 | 大块 UI 重塑（电算化仿真门面） | 4 |
| S9e | 部署上线 | 已有 deploy 骨架，做实 docker-compose 一键拉起 | 5 |

排序理由：从最具体、可立刻端到端验收的「报表导出」起步，风险递增、每步可验收；界面仿真最虚最后做；部署收尾。

## 1. S9a 报表导出（本子切片）

### 决策（grill-me Q2–Q4 拍板）
- **Q2 生成方/格式**：**后端 Apache POI → xlsx**（口径唯一权威、与 BigDecimal 红线一致）；**PDF 暂不做**（xlsx 老师可直接打开/存档，够用）。
- **Q3 范围**：全套核算账表——**科目余额表、资产负债表、利润表、现金流量表、明细账、辅助账**（成绩统计导出留 S9a-2）。
- **Q4 打包形态**：**单报表按需导出 + 全套多 sheet 打包，两端都做**。

### 架构归属（技术决策，ADR-019）
- 导出/POI 序列化属**基础设施**，**不污染 `accounting-core` 领域**。
- 新建 `finlab-bootstrap` 内 `com.finlab.report` 包（镜像 `com.finlab.audit` 范式，承 ADR-010）：
  - `ReportExportService`：只经 **`accounting-api` 的 `ReportingService`** 公开接口取数（不碰 core/infra），用 POI 构建 `XSSFWorkbook` → `byte[]`。
  - `ReportExportController`：下载端点，`ResponseEntity<byte[]>` + `Content-Disposition: attachment` + xlsx MIME。
- POI 依赖（`poi-ooxml` 5.3.0）**只进 bootstrap pom**，accounting-core 零改，**ArchUnit 零 churn**。
- 金额写 Excel **数值单元格**（`BigDecimal.value().doubleValue()` 仅用于展示序列化、非金额计算，不违红线）+ `#,##0.00` 数字格式，保持可求和。

### 端点
```
GET /api/account-sets/{setId}/reports/export?period=YYYY-MM&report=<type>[&accountCode=]
    → 单报表 xlsx。type ∈ trial-balance|balance-sheet|income-statement|cash-flow|subsidiary-ledger|auxiliary
      （subsidiary-ledger / auxiliary 需 accountCode）
GET /api/account-sets/{setId}/reports/export/workbook?period=YYYY-MM
    → 全套账表 xlsx（多 sheet：科目余额表/资产负债表/利润表/现金流量表/明细账(全科目堆叠)/辅助账(有辅助的科目)）
```
- 安全：落在既有 `/api/account-sets/**`（仅需认证）；学生导出本人账套、教师可导任意（租户隔离由 CurrentContext + 服务层保证）。
- 全套工作簿的明细账/辅助账：遍历科目余额表行的 accountCode，逐科目取数；明细账全科目堆叠到一个 sheet，辅助账仅收录返回非空辅助行的科目。

### 测试（§6 报表展示=灰盒）
- `ReportExportServiceTest`（纯单测，stub `ReportingService` 返回 fixture 视图）：导出 → POI 回读 → 断言 sheet 名 + 关键单元格（金额、表头、合计、勾稽）。无需 DB。
- 数据正确性已由 `ReportingServiceIT` 覆盖，导出只验序列化。
- 前端 build 绿；E2E（导出按钮点击触发下载）按需隔离实跑。

### 不做的事（S9a 边界）
- 不做 PDF；不做成绩统计/判分结果导出（→ S9a-2）；不做导入（只导出）；不做考核模式导出门禁（→ S9b 防作弊统一处理）；不做异步/大文件分片（整班批量导出 → S9c 压测时评估）。
</content>
</invoke>
