<script setup lang="ts">
// 实训工作区（自主实训入口）：按「岗位/身份」分类列出全部实训。点「开始实训」弹出选题：
//   ① 系统默认题目（系统内置练习题，自助建题）② 教师发布题目（会计=训练任务 / 纳税·成本·出纳=域作业）。
// 选定题目后进入对应工作区。岗位来自登录会话 posts，可只看本人对应岗位。
import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useSessionStore } from '@/stores/session'
import { trainingApi } from '@/modules/training'
import { assignmentApi } from '@/modules/assignment'
import { errMsg } from '@/shared/utils/apiError'

const router = useRouter()
const session = useSessionStore()

const POST_LABEL: Record<string, string> = {
  PREPARER: '制单', AUDITOR: '审核', BOOKKEEPER: '记账', CASHIER: '出纳', CHIEF: '会计主管',
}
const statusLabel: Record<string, string> = {
  NOT_STARTED: '未开始', IN_PROGRESS: '进行中', SUBMITTED: '已提交', GRADED: '已评分',
}
const myPosts = computed(() => session.posts ?? [])

// source：教师发布题目来源。ACCOUNTING=会计训练任务；TAX/COST/CASHIER=域作业；undefined=仅系统默认题。
type Source = 'ACCOUNTING' | 'TAX' | 'COST' | 'CASHIER' | undefined
interface TrainItem { name: string; desc: string; path: string; source?: Source }
interface Category { key: string; label: string; icon: string; color: string; posts: string[]; items: TrainItem[] }
const CATEGORIES: Category[] = [
  {
    key: 'accounting', label: '会计核算岗', icon: '📒', color: '#1a4d8f',
    posts: ['PREPARER', 'BOOKKEEPER', 'AUDITOR', 'CHIEF'],
    items: [
      { name: '会计核算实训', desc: '建账→期初→填制凭证·记账→账簿报表→期末判分', path: '/student/workspace', source: 'ACCOUNTING' },
      { name: '成本核算实训', desc: '品种法/定额比例法·费用归集分配·完工在产划分·结转', path: '/student/cost', source: 'COST' },
      { name: '辅助生产费用分配', desc: '直接/交互/代数/计划成本四法', path: '/student/aux' },
      { name: '分批法成本核算', desc: '按批别归集·跨期累计·完工批结转', path: '/student/batch' },
      { name: '分步法成本核算', desc: '逐步结转 / 平行结转两法', path: '/student/step' },
    ],
  },
  {
    key: 'cashier', label: '出纳岗', icon: '💵', color: '#0e9f6e',
    posts: ['CASHIER'],
    items: [
      { name: '出纳实训', desc: '现金/银行日记账·银行对账·余额调节表', path: '/student/cashier', source: 'CASHIER' },
    ],
  },
  {
    key: 'tax', label: '税务办税岗', icon: '🧾', color: '#c2740c',
    posts: [],
    items: [
      { name: '增值税申报', desc: '一般/小规模·销项进项·应纳税额·缴款完税', path: '/student/tax', source: 'TAX' },
      { name: '企业所得税', desc: '纳税调整·应纳税所得额·汇算缴款', path: '/student/cit' },
      { name: '个人所得税', desc: '七级超额累进·专项扣除·代扣代缴', path: '/student/iit' },
      { name: '附加税费', desc: '城建税/教育费附加·计提缴款', path: '/student/surtax' },
    ],
  },
  {
    key: 'fa', label: '财务管理岗', icon: '📊', color: '#7c3aed',
    posts: ['CHIEF'],
    items: [{ name: '财务分析实训', desc: '偿债/盈利/营运/发展 四类比率分析', path: '/student/analysis' }],
  },
  {
    key: 'capstone', label: '综合实训', icon: '🏭', color: '#4f46e5',
    posts: [],
    items: [{ name: '分行业综合实训', desc: '工业/商业整月业务包·会计+纳税+分析联动', path: '/student/capstone' }],
  },
]

const onlyMine = ref(false)
function matchMine(c: Category) { return c.posts.length === 0 || c.posts.some(p => myPosts.value.includes(p)) }
const visibleCategories = computed(() =>
  (onlyMine.value && myPosts.value.length ? CATEGORIES.filter(matchMine) : CATEGORIES))

// —— 选题弹窗 ——
interface TeacherTask {
  kind: 'task' | 'assign'; id: number; domain?: string; title: string
  period?: string; mode?: string; status?: string; score?: number | null
  durationMinutes?: number | null; description?: string | null
}
const pickOpen = ref(false)
const pickItem = ref<TrainItem | null>(null)
const teacherTasks = ref<TeacherTask[]>([])
const loadingTasks = ref(false)
const busy = ref(false)
const defaultMode = ref<'PRACTICE' | 'EXAM'>('PRACTICE')   // 系统默认题的作答模式：练习 / 考试
const DOMAIN_ROUTE: Record<string, string> = { TAX: '/student/tax', COST: '/student/cost', CASHIER: '/student/cashier' }

async function openPick(item: TrainItem) {
  pickItem.value = item
  teacherTasks.value = []
  defaultMode.value = 'PRACTICE'
  pickOpen.value = true
  if (!item.source) return
  loadingTasks.value = true
  try {
    if (item.source === 'ACCOUNTING') {
      const all = await trainingApi.listStudentTasks()
      teacherTasks.value = all.map(t => ({
        kind: 'task', id: t.taskId!, title: t.title ?? '会计实训任务', period: t.period,
        mode: t.mode, status: t.status, score: t.score, durationMinutes: t.durationMinutes,
        description: t.description,
      }))
    } else {
      const all = await assignmentApi.myAssignments()
      teacherTasks.value = all.filter(a => a.domain === item.source).map(a => ({
        kind: 'assign', id: a.assignmentId, domain: a.domain, title: a.title,
        period: a.period, mode: a.mode, status: a.status, score: a.score,
      }))
    }
  } catch (e) { ElMessage.error(errMsg(e)) } finally { loadingTasks.value = false }
}

// 系统默认题目：自助建题进入，可选练习/考试模式。会计默认=清当前任务起一份新练习。
async function startDefault() {
  const it = pickItem.value
  if (!it) return
  if (defaultMode.value === 'EXAM') {
    try {
      await ElMessageBox.confirm(
        '本场为限时考试：请独立完成；交卷后账套锁定、不可再修改；考试模式不显示标准答案。确定进入考试？',
        '进入考试模式', { confirmButtonText: '进入考试', cancelButtonText: '再想想', type: 'warning' })
    } catch { return }
  }
  session.setContext({ trainingMode: defaultMode.value, taskDescription: null })  // 系统默认题=用按类型标准说明
  if (it.path === '/student/workspace') session.setContext({ taskId: null })
  pickOpen.value = false
  router.push(it.path)
}

// 教师发布题目：会计任务 startTask 进会计工作区；域作业 startAssignment 进对应工作区。
async function startTeacher(t: TeacherTask) {
  busy.value = true
  try {
    if (t.kind === 'task') {
      const r = await trainingApi.startTask(t.id)
      session.setContext({
        accountSetId: r!.id ?? null, taskId: t.id, period: t.period ?? session.period,
        trainingMode: t.mode === 'EXAM' ? 'EXAM' : 'PRACTICE', examDurationMinutes: t.durationMinutes ?? null,
        taskDescription: t.description ?? null,
      })
      pickOpen.value = false
      router.push('/student/workspace')
    } else {
      const s = await assignmentApi.startAssignment(t.id)
      session.setContext({
        accountSetId: s.accountSetId, period: t.period ?? session.period,
        trainingMode: t.mode === 'EXAM' ? 'EXAM' : 'PRACTICE',
        taskDescription: t.description ?? null,
      })
      const route = DOMAIN_ROUTE[t.domain ?? ''] ?? pickItem.value?.path ?? '/student'
      pickOpen.value = false
      router.push(`${route}?assignTask=${s.domainTaskId}&setId=${s.accountSetId}`)
    }
    ElMessage.success('进入实训')
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}
</script>

<template>
  <el-card class="blk" shadow="never">
    <template #header>
      <b>🧩 实训工作区 · 按岗位选择实训</b>
      <span class="hint">点「开始实训」选择题目（系统默认 / 教师发布）后进入练习</span>
      <el-checkbox v-if="myPosts.length" v-model="onlyMine" size="small" style="float:right">只看我对应岗位</el-checkbox>
    </template>

    <div v-if="myPosts.length" class="mypost">
      我的岗位：
      <el-tag v-for="p in myPosts" :key="p" size="small" effect="plain" style="margin-left:4px">{{ POST_LABEL[p] ?? p }}</el-tag>
    </div>
    <div v-else class="mypost muted">未分配岗位（教师/管理员分配后可按岗位过滤；当前展示全部实训）</div>

    <div class="cats">
      <div v-for="c in visibleCategories" :key="c.key" class="cat">
        <div class="cat-h" :style="{ borderColor: c.color }">
          <span class="cat-ic">{{ c.icon }}</span>
          <span class="cat-l" :style="{ color: c.color }">{{ c.label }}</span>
          <el-tag v-if="myPosts.length && matchMine(c) && c.posts.length" size="small" type="success" effect="dark" style="margin-left:8px">适合你的岗位</el-tag>
          <span v-for="p in c.posts" :key="p" class="cat-post">{{ POST_LABEL[p] ?? p }}</span>
        </div>
        <div class="items">
          <div v-for="it in c.items" :key="it.path" class="item">
            <div class="it-main">
              <div class="it-n">{{ it.name }}</div>
              <div class="it-d">{{ it.desc }}</div>
            </div>
            <el-button size="small" type="primary" :style="{ background: c.color, borderColor: c.color }" @click="openPick(it)">开始实训</el-button>
          </div>
        </div>
      </div>
    </div>
    <el-empty v-if="visibleCategories.length === 0" description="当前岗位暂无对应实训，取消「只看我对应岗位」查看全部" :image-size="60" />

    <!-- 选题弹窗 -->
    <el-dialog v-model="pickOpen" :title="`选择题目 · ${pickItem?.name ?? ''}`" width="620px" v-loading="busy">
      <div class="pick-sec">
        <div class="pick-h">📦 系统默认题目<span class="pick-sub">（系统内置练习题，下方模式开关仅对这道题生效）</span></div>
        <div class="pick-mode">
          本题作答模式：
          <el-radio-group v-model="defaultMode" size="small">
            <el-radio-button label="PRACTICE">练习模式</el-radio-button>
            <el-radio-button label="EXAM">考试模式</el-radio-button>
          </el-radio-group>
          <span class="pick-mode-tip">{{ defaultMode === 'EXAM' ? '限时·交卷后锁定·不显示答案' : '可反复订正·交卷后看标准答案精讲' }}</span>
        </div>
        <div class="pick-row">
          <div>
            <div class="pick-n">系统内置题目</div>
            <div class="pick-d">{{ pickItem?.desc }}</div>
          </div>
          <el-button :type="defaultMode === 'EXAM' ? 'danger' : 'primary'" size="small" @click="startDefault">
            {{ defaultMode === 'EXAM' ? '开始考试' : '开始练习' }}
          </el-button>
        </div>
      </div>

      <div class="pick-sec">
        <div class="pick-h">👩‍🏫 教师发布题目<span class="pick-sub">（练习/考核由教师发布时设定，见各题标签；上面的模式开关对这里不生效）</span></div>
        <div v-if="!pickItem?.source" class="pick-empty">该实训暂仅提供系统练习题（教师未对此类发布题目）。</div>
        <div v-else v-loading="loadingTasks">
          <div v-if="teacherTasks.length === 0 && !loadingTasks" class="pick-empty">暂无教师发布的题目，可先用系统默认题练习。</div>
          <div v-for="t in teacherTasks" :key="t.kind + t.id" class="pick-row">
            <div>
              <div class="pick-n">{{ t.title }}
                <el-tag size="small" :type="t.mode === 'EXAM' ? 'danger' : 'warning'" style="margin-left:6px">{{ t.mode === 'EXAM' ? '考核' : '练习' }}</el-tag>
                <el-tag v-if="t.status" size="small" effect="plain" style="margin-left:4px">{{ statusLabel[t.status] ?? t.status }}</el-tag>
              </div>
              <div class="pick-d">期间 {{ t.period ?? '—' }}<span v-if="t.score != null"> · 得分 {{ t.score }}</span></div>
            </div>
            <el-button type="primary" size="small" plain @click="startTeacher(t)">
              {{ t.status === 'NOT_STARTED' ? '开始' : '继续' }}
            </el-button>
          </div>
        </div>
      </div>
    </el-dialog>
  </el-card>
</template>

<style scoped>
.blk { border: 1px solid #e6ecf5; border-radius: 12px; }
.blk :deep(.el-card__header) { padding: 12px 16px; }
.hint { color: #94a3b8; font-size: 12px; margin-left: 10px; }
.mypost { font-size: 12.5px; color: #5a6678; margin-bottom: 14px; }
.mypost.muted { color: #94a3b8; }
.cats { display: flex; flex-direction: column; gap: 16px; }
.cat-h { display: flex; align-items: center; gap: 6px; border-left: 4px solid; padding: 2px 0 6px 10px; }
.cat-ic { font-size: 16px; }
.cat-l { font-weight: 700; font-size: 14px; }
.cat-post { font-size: 11px; color: #8a97ac; background: #f1f5fb; border-radius: 8px; padding: 1px 7px; margin-left: 4px; }
.items { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 10px; margin-top: 10px; padding-left: 12px; }
.item { display: flex; align-items: center; justify-content: space-between; gap: 10px; background: #f8fafd; border: 1px solid #e6ecf5; border-radius: 10px; padding: 11px 13px; transition: box-shadow .15s, transform .15s; }
.item:hover { box-shadow: 0 3px 12px rgba(37,99,201,.12); transform: translateY(-1px); }
.it-n { font-weight: 600; color: #1f2d44; font-size: 13.5px; }
.it-d { font-size: 11.5px; color: #8a97ac; margin-top: 3px; line-height: 1.4; }
.pick-sec { margin-bottom: 16px; }
.pick-h { font-weight: 600; color: #1f2d44; font-size: 13px; margin-bottom: 8px; }
.pick-row { display: flex; align-items: center; justify-content: space-between; gap: 10px; background: #f8fafd; border: 1px solid #e6ecf5; border-radius: 8px; padding: 9px 12px; margin-bottom: 8px; }
.pick-n { font-weight: 600; color: #1f2d44; font-size: 13px; }
.pick-d { font-size: 11.5px; color: #8a97ac; margin-top: 2px; }
.pick-empty { font-size: 12px; color: #94a3b8; padding: 6px 2px; }
.pick-mode { display: flex; align-items: center; gap: 8px; font-size: 12.5px; color: #5a6678; margin-bottom: 8px; }
.pick-mode-tip { font-size: 11.5px; color: #94a3b8; }
.pick-sub { font-size: 11px; color: #94a3b8; font-weight: 400; margin-left: 6px; }
</style>
