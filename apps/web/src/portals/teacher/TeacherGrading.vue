<script setup lang="ts">
import { ref, watch, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { trainingApi } from '@/modules/training'
import { gradingApi, type StandardLineDto, type GradingResultView } from '@/modules/grading'
import { assistantApi } from '@/modules/assistant'
import { errMsg } from '@/shared/utils/apiError'

type Task = Awaited<ReturnType<typeof trainingApi.listTasks>>[number]
type Submission = Awaited<ReturnType<typeof trainingApi.listTaskSubmissions>>[number]

const tasks = ref<Task[]>([])
const taskId = ref<number | null>(null)
const loading = ref(false)
const saving = ref(false)
const industryLabel: Record<string, string> = { MANUFACTURING: '工业', COMMERCE: '商业', SERVICE: '服务业' }

// —— 标准答案维护 ——
interface LineRow { accountCode: string; accountName: string; direction: 'DEBIT' | 'CREDIT'; expectedClosing: number | null; weight: number }
const blank = (): LineRow => ({ accountCode: '', accountName: '', direction: 'DEBIT', expectedClosing: null, weight: 10 })
const lines = ref<LineRow[]>([blank()])
const totalWeight = () => lines.value.reduce((s, l) => s + (l.weight || 0), 0)
function addRow() { lines.value.push(blank()) }
function delRow(i: number) { lines.value.splice(i, 1) }

// 选任务时回显已存标准答案（无则给一空行供录入）
const loadingStandard = ref(false)
async function loadStandard() {
  if (!taskId.value) { lines.value = [blank()]; return }
  loadingStandard.value = true
  try {
    const std = await gradingApi.getStandard(taskId.value)
    lines.value = std.length
      ? std.map(s => ({
          accountCode: s.accountCode ?? '', accountName: s.accountName ?? '',
          direction: s.direction === 'CREDIT' ? 'CREDIT' : 'DEBIT',
          expectedClosing: s.expectedClosing ?? null, weight: s.weight ?? 10,
        }))
      : [blank()]
  } catch (e) { ElMessage.error('加载标准答案失败：' + errMsg(e)) } finally { loadingStandard.value = false }
}

// —— AI 生成标准答案草稿（BizClaw，仅建议，教师校对后保存才生效）——
const drafting = ref(false)
async function aiDraft() {
  if (!taskId.value) { ElMessage.warning('请先选择实训任务'); return }
  const task = tasks.value.find(t => t.id === taskId.value)
  let desc = ''
  try {
    const r = await ElMessageBox.prompt(
      '描述本题业务，AI 据此推断各科目期末余额作为草稿（仅建议，需你逐行校对后保存才生效）',
      'AI 生成标准答案草稿', { inputType: 'textarea', confirmButtonText: '生成', cancelButtonText: '取消' })
    desc = r.value ?? ''
  } catch { return }
  if (!desc.trim()) return
  drafting.value = true
  try {
    const draft = await assistantApi.draftStandardAnswer(desc.trim(), task?.industry ?? '')
    if (draft.lines.length) {
      lines.value = draft.lines.map(l => ({
        accountCode: l.accountCode ?? '',
        accountName: l.accountName ?? '',
        direction: l.direction === 'CREDIT' ? 'CREDIT' : 'DEBIT',
        expectedClosing: l.expectedClosing,
        weight: l.weight || 10,
      }))
      ElMessage.success(`AI 生成 ${draft.lines.length} 条草稿，请校对后点"保存标准答案"`)
    } else {
      ElMessageBox.alert(draft.note || 'AI 未能给出结构化草稿', 'AI 草稿（参考）')
    }
  } catch (e) { ElMessage.error(String(e instanceof Error ? e.message : e)) }
  finally { drafting.value = false }
}

async function save() {
  if (!taskId.value) { ElMessage.warning('请先选择实训任务'); return }
  const valid = lines.value.filter(l => l.accountCode.trim() && (l.expectedClosing ?? 0) !== 0 && l.weight > 0)
  if (valid.length === 0) { ElMessage.warning('至少录入一条有效标准答案（科目+金额+权重）'); return }
  const body: StandardLineDto[] = valid.map(l => ({
    accountCode: l.accountCode.trim(),
    accountName: l.accountName.trim() || l.accountCode.trim(),
    direction: l.direction,
    expectedClosing: l.expectedClosing as number,
    weight: l.weight,
  }))
  saving.value = true
  try {
    await gradingApi.setStandard(taskId.value, body)
    ElMessage.success(`标准答案已保存（${body.length} 条 / 总权重 ${totalWeight()}）`)
  } catch (e) { ElMessage.error(errMsg(e)) } finally { saving.value = false }
}

// —— 全班作答看板 + 改分 ——
const subs = ref<Submission[]>([])
const subLoading = ref(false)
const statusLabel: Record<string, string> = { NOT_STARTED: '未开始', IN_PROGRESS: '进行中', SUBMITTED: '已提交', GRADED: '已评分' }
const lineTagType: Record<string, 'success' | 'danger' | 'info' | 'warning'> = { CORRECT: 'success', WRONG_AMOUNT: 'danger', WRONG_DIRECTION: 'danger', MISSING: 'info' }
const lineStatusLabel: Record<string, string> = { CORRECT: '正确', WRONG_AMOUNT: '金额错', WRONG_DIRECTION: '方向反', MISSING: '未填' }
const dirLabel = (d?: string) => (d === 'DEBIT' ? '借' : d === 'CREDIT' ? '贷' : '')
const money = (n?: number) => (n ?? 0).toFixed(2)

async function loadSubs() {
  if (!taskId.value) { subs.value = []; return }
  subLoading.value = true
  try { subs.value = await trainingApi.listTaskSubmissions(taskId.value) } finally { subLoading.value = false }
}

// —— 成绩统计导出（S9a-2）——
const exporting = ref(false)
async function exportGrades() {
  if (!taskId.value) { ElMessage.warning('请先选择实训任务'); return }
  exporting.value = true
  try {
    await trainingApi.exportTaskGrades(taskId.value)
    ElMessage.success('已导出班级成绩单 xlsx')
  } catch (e) { ElMessage.error(errMsg(e)) } finally { exporting.value = false }
}

const drawer = ref(false)
const detail = ref<GradingResultView | null>(null)
const reviewing = ref<Submission | null>(null)
const reviewScore = ref<number | null>(null)
const reviewComment = ref('')

async function openReview(row: Submission) {
  if (!row.studentTaskId) return
  try {
    detail.value = await gradingApi.getResult(row.studentTaskId)
    if (!detail.value) { ElMessage.info('该学生尚未判分'); return }
    reviewing.value = row
    reviewScore.value = detail.value.score ?? null
    reviewComment.value = detail.value.reviewComment ?? ''
    drawer.value = true
  } catch (e) { ElMessage.error(errMsg(e)) }
}
// —— AI 评语建议（填入意见框，教师可改，纯参考）——
const commenting = ref(false)
async function aiComment() {
  if (!reviewing.value?.studentTaskId) return
  commenting.value = true
  try { reviewComment.value = await assistantApi.suggestComment(reviewing.value.studentTaskId) }
  catch (e) { ElMessage.error(String(e instanceof Error ? e.message : e)) }
  finally { commenting.value = false }
}
async function applyReview() {
  if (!reviewing.value?.studentTaskId || reviewScore.value == null) return
  try {
    detail.value = await trainingApi.reviewScore(
      reviewing.value.studentTaskId, reviewScore.value, reviewComment.value) ?? null
    ElMessage.success('已改分')
    drawer.value = false
    loadSubs()
  } catch (e) { ElMessage.error(errMsg(e)) }
}

watch(taskId, () => { loadSubs(); loadStandard() })
onMounted(async () => {
  loading.value = true
  try { tasks.value = await trainingApi.listTasks() } finally { loading.value = false }
})
</script>

<template>
  <div v-loading="loading">
    <el-card style="margin-bottom:12px">
      <el-form inline>
        <el-form-item label="实训任务">
          <el-select v-model="taskId" placeholder="选择任务" style="width:360px" filterable>
            <el-option v-for="t in tasks" :key="t.id" :value="t.id!"
                       :label="`#${t.id} ${t.title}（${industryLabel[t.industry!] ?? t.industry} · ${t.period}）`" />
          </el-select>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 标准答案维护 -->
    <el-card style="margin-bottom:12px" v-loading="loadingStandard">
      <template #header>
        <b>标准答案维护</b>
        <span style="color:#909399;font-size:12px;margin-left:10px">判分口径：学生账套各科目期末余额对标准答案，按权重计分（选任务后自动回显已存答案）</span>
        <el-button size="small" style="float:right" @click="addRow">+ 增加科目</el-button>
        <el-button size="small" type="success" plain style="float:right;margin-right:8px"
                   :loading="drafting" :disabled="!taskId" @click="aiDraft">🤖 AI 生成草稿</el-button>
      </template>
      <el-table :data="lines" size="small" border>
        <el-table-column type="index" width="44" />
        <el-table-column label="科目编码" width="140">
          <template #default="{ row }"><el-input v-model="row.accountCode" placeholder="如 1001" /></template>
        </el-table-column>
        <el-table-column label="科目名称" min-width="160">
          <template #default="{ row }"><el-input v-model="row.accountName" placeholder="如 库存现金" /></template>
        </el-table-column>
        <el-table-column label="应在方向" width="120">
          <template #default="{ row }">
            <el-select v-model="row.direction">
              <el-option label="借" value="DEBIT" /><el-option label="贷" value="CREDIT" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="标准期末余额" width="170">
          <template #default="{ row }"><el-input v-model.number="row.expectedClosing" type="number" placeholder="0.00" /></template>
        </el-table-column>
        <el-table-column label="权重(分)" width="120">
          <template #default="{ row }"><el-input v-model.number="row.weight" type="number" /></template>
        </el-table-column>
        <el-table-column width="60">
          <template #default="{ $index }"><el-button link type="danger" @click="delRow($index)">删</el-button></template>
        </el-table-column>
      </el-table>
      <div style="display:flex;align-items:center;gap:16px;margin-top:12px">
        <span>总权重 <b>{{ totalWeight() }}</b>（满分按权重折算为 100）</span>
        <el-button type="primary" :loading="saving" :disabled="!taskId" @click="save">保存标准答案（覆盖）</el-button>
      </div>
    </el-card>

    <!-- 全班作答看板 -->
    <el-card v-loading="subLoading">
      <template #header>
        <b>全班作答 · 批改复核</b>
        <el-button size="small" style="float:right" :disabled="!taskId" @click="loadSubs">刷新</el-button>
        <el-button size="small" type="success" plain style="float:right;margin-right:8px"
                   :loading="exporting" :disabled="!taskId" @click="exportGrades">导出成绩(xlsx)</el-button>
      </template>
      <el-table :data="subs" stripe>
        <el-table-column prop="studentId" label="学号" width="140" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">{{ statusLabel[row.status] ?? row.status }}</template>
        </el-table-column>
        <el-table-column label="账套" width="90">
          <template #default="{ row }">{{ row.accountSetId ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="得分" width="100">
          <template #default="{ row }">
            <el-tag v-if="row.score != null" :type="row.score >= 60 ? 'success' : 'danger'">{{ row.score }} 分</el-tag>
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140">
          <template #default="{ row }">
            <el-button size="small" :disabled="row.status !== 'GRADED'" @click="openReview(row)">查看/改分</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!subLoading && subs.length === 0" description="选择任务后显示学生作答（学生提交判分后出现成绩）" />
    </el-card>

    <!-- 判分详情 + 改分 -->
    <el-drawer v-model="drawer" :title="`批改 · 学号 ${reviewing?.studentId ?? ''}`" size="62%">
      <div v-if="detail">
        <el-descriptions :column="2" border style="margin-bottom:12px">
          <el-descriptions-item label="自动分">{{ detail.autoScore }}</el-descriptions-item>
          <el-descriptions-item label="生效分">
            <el-tag :type="(detail.score ?? 0) >= 60 ? 'success' : 'danger'">{{ detail.score }} 分</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="得分权重" :span="2">{{ detail.earnedWeight }} / {{ detail.totalWeight }}</el-descriptions-item>
        </el-descriptions>

        <el-form inline style="margin-bottom:12px">
          <el-form-item label="改分">
            <el-input-number v-model="reviewScore" :min="0" :max="100" />
          </el-form-item>
          <el-form-item label="意见">
            <el-input v-model="reviewComment" placeholder="复核意见（可空）" style="width:240px" />
          </el-form-item>
          <el-form-item>
            <el-button type="success" plain :loading="commenting" @click="aiComment">🤖 AI 评语</el-button>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="applyReview">保存改分</el-button>
          </el-form-item>
        </el-form>

        <el-table :data="detail.lines" size="small" border>
          <el-table-column prop="accountCode" label="科目" width="80" />
          <el-table-column prop="accountName" label="名称" min-width="120" />
          <el-table-column label="应在方向" width="80" align="center">
            <template #default="{ row }">{{ dirLabel(row.expectedDirection) }}</template>
          </el-table-column>
          <el-table-column label="标准期末" align="right" width="110">
            <template #default="{ row }">{{ money(row.expectedClosing) }}</template>
          </el-table-column>
          <el-table-column label="学生期末" align="right" width="110">
            <template #default="{ row }">{{ row.actualClosing == null ? '—' : money(row.actualClosing) }}</template>
          </el-table-column>
          <el-table-column label="结论" width="90" align="center">
            <template #default="{ row }">
              <el-tag :type="lineTagType[row.status]" size="small">{{ lineStatusLabel[row.status] ?? row.status }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="message" label="说明" min-width="180" />
        </el-table>
      </div>
    </el-drawer>
  </div>
</template>
