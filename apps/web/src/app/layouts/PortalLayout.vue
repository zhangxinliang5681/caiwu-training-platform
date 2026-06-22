<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useSessionStore } from '@/stores/session'
import { PORTALS, portalKeyToRole } from '@/app/menus'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()

const portalRole = computed(() => portalKeyToRole[route.path.split('/')[1]] ?? 'STUDENT')
const portal = computed(() => PORTALS[portalRole.value])
const isStudent = computed(() => portalRole.value === 'STUDENT')

// 「实训上下文」仅在真正进入某个实训工作区时显示（工作台/实训入口/成绩等概览页不挂账套上下文）。
const WORKSPACE_PATHS = [
  '/student/workspace', '/student/cost', '/student/aux', '/student/batch', '/student/step',
  '/student/tax', '/student/cit', '/student/iit', '/student/surtax', '/student/analysis',
  '/student/cashier', '/student/capstone',
]
const inWorkspace = computed(() => isStudent.value && WORKSPACE_PATHS.some(p => route.path.startsWith(p)))

// 各实训的题目说明（按工作区路由）。操作时常驻可见、可收起，便于学生随时对照要求。
const TASK_DESC: Record<string, { title: string; desc: string }> = {
  '/student/workspace': { title: '会计核算实训', desc: '完成经济业务的全流程核算：建账 → 录入期初余额并激活账套 → 填制记账凭证并记账（借贷必平，触及现金类科目须标注现金流量项目）→ 查看账簿与三大报表 → 期末提交判分。' },
  '/student/cost': { title: '成本核算实训', desc: '按所选方法核算产品成本：分配制造费用 → 在完工产品与月末在产品之间划分成本 → 计算完工单位成本 → 将完工产品成本结转入库（借库存商品/贷生产成本）。' },
  '/student/aux': { title: '辅助生产费用分配', desc: '用直接/交互/代数/计划成本法之一，将辅助生产车间归集的费用分配给各受益单位，并核对分配差异。' },
  '/student/batch': { title: '分批法成本核算', desc: '按产品批别归集生产费用，区分完工批次与未完工批次：完工批结转产成品成本（含期初在产累计），未完工批留存继续归集。' },
  '/student/step': { title: '分步法成本核算', desc: '按生产步骤核算成本：逐步结转法将上一步完工半成品成本转入下一步、末步完工为产成品；平行结转法各步平行计算计入产成品的份额后汇总。' },
  '/student/tax': { title: '增值税申报实训', desc: '根据销项与进项资料计算本期应纳税额（或期末留抵），填列增值税纳税申报表，并就应纳税额缴款完税（借应交税费/贷银行存款，挂现金流量项目 C06）。' },
  '/student/cit': { title: '企业所得税实训', desc: '在会计利润总额基础上做纳税调整（调增/调减），计算应纳税所得额与应纳所得税额，完成汇算缴款。' },
  '/student/iit': { title: '个人所得税实训', desc: '按七级超额累进税率与专项（附加）扣除计算应纳个人所得税，完成代扣代缴。' },
  '/student/surtax': { title: '附加税费实训', desc: '以本期增值税额为计税依据，计提城市维护建设税及教育费附加（借税金及附加/贷应交税费），并缴纳入库。' },
  '/student/analysis': { title: '财务分析实训', desc: '依据报表数据计算偿债能力、盈利能力、营运能力、发展能力四类财务比率，并据以判断企业财务状况。' },
  '/student/cashier': { title: '出纳实训', desc: '登记现金/银行存款日记账，依据银行对账单逐笔勾对，查找未达账项，编制银行存款余额调节表使账实相符。' },
  '/student/capstone': { title: '分行业综合实训', desc: '面向工业/商业整月业务包，贯通会计核算、纳税申报与财务分析三个环节，形成综合实训成绩。' },
}
const currentDesc = computed(() => {
  const hit = Object.keys(TASK_DESC).find(p => route.path.startsWith(p))
  if (!hit) return null
  const base = TASK_DESC[hit]
  // 教师题目自带说明优先；否则用系统按类型的标准说明。
  return session.taskDescription ? { title: base.title, desc: session.taskDescription } : base
})
const isExam = computed(() => session.trainingMode === 'EXAM')
const descOpen = ref(true)   // 题目说明默认展开，可收起以免占用空间（不影响操作）

function logout() {
  session.logout()
  router.push('/login')
}
</script>

<template>
  <el-container class="portal">
    <el-header class="topbar">
      <span class="logo">链</span>
      <span class="brand">
        <b>链友融</b>
        <i>财务综合实训平台</i>
      </span>
      <span class="portal-chip">{{ portal.title }}</span>
      <span class="sp" />
      <span v-if="inWorkspace && session.accountSetId" class="ctx-mini">
        账套 #{{ session.accountSetId }} · {{ session.period }}
      </span>
      <span class="user">
        <span class="avatar">{{ (session.userName || '用')[0] }}</span>
        {{ session.userName }}<em>{{ session.roleLabel }}</em>
      </span>
      <el-button size="small" text class="logout" @click="logout">退出</el-button>
    </el-header>

    <el-container>
      <el-aside width="208px" class="aside">
        <el-menu :default-active="route.path" router>
          <el-menu-item v-for="m in portal.menu" :key="m.path" :index="m.path">
            <span class="m-ico">{{ m.icon }}</span>{{ m.title }}
          </el-menu-item>
        </el-menu>
        <div class="aside-foot">© 2026 链友融</div>
      </el-aside>

      <el-main class="main">
        <div v-if="inWorkspace && currentDesc" class="task-panel" :class="{ exam: isExam }">
          <div class="tp-head">
            <span class="tp-mode" :class="isExam ? 'exam' : 'practice'">{{ isExam ? '🛑 考试模式' : '✏️ 练习模式' }}</span>
            <b class="tp-title">{{ currentDesc.title }}</b>
            <span class="tp-meta">账套 #{{ session.accountSetId ?? '—' }} · 期间 {{ session.period }} · 岗位 {{ session.post ?? '—' }}</span>
            <span class="sp" />
            <el-button text size="small" class="tp-toggle" @click="descOpen = !descOpen">
              {{ descOpen ? '收起说明 ▲' : '展开题目说明 ▼' }}
            </el-button>
          </div>
          <div v-show="descOpen" class="tp-body">
            <div class="tp-desc"><b>题目说明：</b>{{ currentDesc.desc }}</div>
            <div v-if="isExam" class="tp-rules">
              📋 考试须知：本场为限时考试，请在规定时间内独立完成；<b>交卷后账套锁定、不可再修改</b>；考试模式<b>不显示标准答案</b>；倒计时归零将自动交卷。
            </div>
          </div>
        </div>
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.portal { height: 100vh; }
.topbar { display: flex; align-items: center; gap: 12px; padding: 0 18px;
  background: var(--brand-grad); color: #fff; box-shadow: var(--shadow-sm); }
.logo { width: 30px; height: 30px; border-radius: 8px; background: rgba(255,255,255,.18); border: 1px solid rgba(255,255,255,.35);
  display: flex; align-items: center; justify-content: center; font-weight: 800; font-size: 16px; }
.brand { display: flex; flex-direction: column; line-height: 1.15; }
.brand b { font-size: 16px; letter-spacing: 1px; }
.brand i { font-style: normal; font-size: 11px; opacity: .85; }
.portal-chip { background: rgba(255,255,255,.18); border: 1px solid rgba(255,255,255,.3); border-radius: 12px;
  padding: 2px 12px; font-size: 12.5px; margin-left: 6px; }
.sp { flex: 1; }
.ctx-mini { font-size: 12px; opacity: .9; }
.user { display: flex; align-items: center; gap: 7px; font-size: 13px; }
.user .avatar { width: 26px; height: 26px; border-radius: 50%; background: rgba(255,255,255,.22); border: 1px solid rgba(255,255,255,.35);
  display: flex; align-items: center; justify-content: center; font-size: 13px; }
.user em { font-style: normal; opacity: .8; font-size: 11.5px; margin-left: 3px; }
.topbar :deep(.logout.el-button) { color: #fff; opacity: .9; }
.topbar :deep(.logout.el-button:hover) { opacity: 1; }

.aside { background: #fbfcfe; border-right: 1px solid var(--line); display: flex; flex-direction: column; }
.aside :deep(.el-menu) { border-right: 0; background: transparent; padding: 10px 8px; flex: 1; }
.aside :deep(.el-menu-item) { border-radius: 10px; margin: 2px 0; height: 44px; color: var(--sub); }
.aside :deep(.el-menu-item.is-active) { background: var(--brand-soft); color: var(--brand); font-weight: 600; }
.aside :deep(.el-menu-item:hover) { background: #f0f4fb; }
.m-ico { margin-right: 8px; font-size: 15px; }
.aside-foot { padding: 12px 16px; font-size: 11px; color: var(--muted); border-top: 1px solid var(--line); }

.main { background: var(--bg); padding: 18px; }

/* 题目说明 + 模式信息条（工作区内常驻、可收起、不挡操作） */
.task-panel { margin-bottom: 14px; background: #fff; border: 1px solid var(--line); border-radius: 10px;
  box-shadow: var(--shadow-sm); overflow: hidden; }
.task-panel.exam { border-color: #f0a3a3; box-shadow: 0 0 0 2px rgba(220,38,38,.08); }
.tp-head { display: flex; align-items: center; gap: 10px; padding: 9px 14px; }
.task-panel.exam .tp-head { background: linear-gradient(90deg, #fdecec, #fff6f6); }
.tp-mode { font-weight: 700; font-size: 12.5px; padding: 2px 10px; border-radius: 12px; }
.tp-mode.practice { background: #fff3da; color: #9a6700; }
.tp-mode.exam { background: #dc2626; color: #fff; }
.tp-title { font-size: 14px; color: #1f2d44; }
.tp-meta { font-size: 12px; color: var(--muted); }
.sp { flex: 1; }
.tp-toggle { color: var(--brand); }
.tp-body { padding: 0 14px 12px; border-top: 1px dashed var(--line); }
.tp-desc { font-size: 12.5px; color: #45506a; line-height: 1.6; padding-top: 10px; }
.tp-desc b { color: #1f2d44; }
.tp-rules { margin-top: 8px; font-size: 12px; color: #9a3412; background: #fff7ed; border: 1px solid #fed7aa;
  border-radius: 8px; padding: 7px 10px; line-height: 1.6; }
.tp-rules b { color: #b91c1c; }
</style>
