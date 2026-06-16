# S3 · 凭证录入操作界面 — workpad

切片：S3-voucher-ui ｜ 阶段二 ｜ 开始：2026-06-16
后端无新增，纯前端 UX 升级。参照 `docs/design/财务实训平台_界面设计文档.html`。

## 进度（✅ 全部完成，2026-06-16）
- [x] spec.md + workpad
- [x] `shared/utils/rmb.ts` 大写金额（按整数分算，避免浮点）+ Vitest 8 例（含 1001 内零/100.05 元后到分/跨节补零/0.07 浮点）全绿
- [x] workspace 外壳 `portals/student/workspace/`：任务条（任务名/期间/账套/岗位/**模式标签 练习黄·考核红**/计时/进度/提交判分）+ 步骤导航（建账→期初·激活→填制凭证·记账→账簿报表→提交判分，done/cur/lock 三态，未激活锁报表/提交）+ 双区（左资料区可折叠 + 右操作区随步骤切换）
- [x] 仿真凭证录入屏 `VoucherEntry.vue`：财务深蓝表头、凭证头（字/号/日期/附单据）、多分录（摘要/科目+F7/借/贷/删，借贷二选一）、底部**实时借贷校验**（借贷合计 + 大写金额 + 平衡标签，不平显差额并禁保存）、保存=postVoucher 过账
- [x] `F7Dialog.vue`：编码/名称模糊搜索 + **键盘 ↑↓ 选择 + 回车确认** + 点选；只读本账套科目
- [x] 练习/考核双模式：标签色 + 计时（练习计时不限 / 考核倒计时 45min 到点自动提交）+ 资料区提示差异 + 练习可"订正重做"
- [x] 账簿报表步骤复用 S1（科目余额表/资负/利润/现金流量/明细账）；提交判分复用 S2（确认弹窗 + 分数 + 逐科目）
- [x] 路由 `/student/workspace`（替换 accounting-demo，**旧 AccountingDemo.vue 删除**）+ StudentHome 开始进工作区并带 mode + menus 改"实训工作区"
- [x] E2E 改驱动新工作区（voucher 输入 scope 到 `.fin` 避免与期初输入混淆）3/3 全绿；verify.sh exit 0；rmb 单测 8 绿；vite build 绿

## 验收达成
视觉贴近设计文档（双区 + 仿真深蓝表 + 步骤条 + 模式标签）；截图 `apps/web/e2e/screenshots/student-workspace-100.png`。

## 不做（已在 spec 明确，留后续切片）
审核独立审批 / 记账锁定+反记账+红冲 UI / 期末结转向导 / 纳税申报屏 / 暂存到后端 / 拼音简码 / 科目树。

## 决策
- workspace 取代旧 AccountingDemo 作为操作区主页；路由改 /student/workspace（旧 accounting-demo 移除）。
- 暂存仅前端态（无后端 draft 端点）。审核/结转/申报步骤本切片不做（见 spec 不做清单）。
