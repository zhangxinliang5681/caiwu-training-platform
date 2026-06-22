<script setup lang="ts">
// 教师综合案例出题（S8b-3）：新建分行业整月业务包（业务事件 + 会计标准答案 + 三环节权重）/ 列表 / 软删。
// 标答按科目期末余额维护，前端实时显示试算平衡（借方合计=贷方合计），不平衡时后端 CAPSTONE_STANDARD_UNBALANCED 拒绝。
import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { capstoneApi } from '@/modules/capstone'
import { errMsg } from '@/shared/utils/apiError'

const busy = ref(false)
const cases = ref<capstoneApi.CapstoneCaseView[]>([])
const industryLabel = capstoneApi.INDUSTRY_LABEL
const money = (n?: number | null) => (n ?? 0).toFixed(2)

async function load() {
  busy.value = true
  try { cases.value = await capstoneApi.listAuthoringCases() }
  catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

// ---- 新建表单 ----
const form = ref({
  title: '', industry: 'COMMERCE', difficulty: '★★', period: '2026-06', mode: 'PRACTICE',
  businessDesc: '', accountingWeight: 50, taxWeight: 25, analysisWeight: 25,
})
const events = ref<capstoneApi.CapstoneEventInput[]>([
  { seq: 1, eventDate: '2026-06-05', docType: '采购入库单', summary: '', amount: 0, note: null },
])
const lines = ref<capstoneApi.CapstoneStandardLine[]>([
  { accountCode: '1002', accountName: '银行存款', direction: 'DEBIT', expectedClosing: 0, weight: 10 },
])

const blankEvent = (): capstoneApi.CapstoneEventInput =>
  ({ seq: events.value.length + 1, eventDate: form.value.period + '-15', docType: '', summary: '', amount: 0, note: null })
const blankLine = (): capstoneApi.CapstoneStandardLine =>
  ({ accountCode: '', accountName: '', direction: 'DEBIT', expectedClosing: 0, weight: 10 })

const addEvent = () => events.value.push(blankEvent())
const delEvent = (i: number) => events.value.splice(i, 1)
const addLine = () => lines.value.push(blankLine())
const delLine = (i: number) => lines.value.splice(i, 1)

// 实时试算平衡 + 权重合计
const debitSum = computed(() => lines.value.filter(l => l.direction === 'DEBIT').reduce((s, l) => s + (Number(l.expectedClosing) || 0), 0))
const creditSum = computed(() => lines.value.filter(l => l.direction === 'CREDIT').reduce((s, l) => s + (Number(l.expectedClosing) || 0), 0))
const balanced = computed(() => Math.abs(debitSum.value - creditSum.value) < 0.005)
const stdWeightSum = computed(() => lines.value.reduce((s, l) => s + (Number(l.weight) || 0), 0))
const stageWeightSum = computed(() => Number(form.value.accountingWeight) + Number(form.value.taxWeight) + Number(form.value.analysisWeight))

async function submit() {
  if (!form.value.title.trim()) { ElMessage.warning('请填案例标题'); return }
  if (!balanced.value) { ElMessage.error(`会计标准答案试算不平衡：借 ${money(debitSum.value)} ≠ 贷 ${money(creditSum.value)}`); return }
  if (stageWeightSum.value !== 100) { ElMessage.warning(`三环节权重合计应为 100（当前 ${stageWeightSum.value}）`); return }
  busy.value = true
  try {
    const body: capstoneApi.CreateCapstoneCaseBody = {
      ...form.value,
      events: events.value.map((e, i) => ({ ...e, seq: i + 1, amount: Number(e.amount) || 0 })),
      accountingStandard: lines.value.map(l => ({ ...l, expectedClosing: Number(l.expectedClosing) || 0, weight: Number(l.weight) || 0 })),
      seedKey: null,
    }
    const r = await capstoneApi.createCapstoneCase(body)
    ElMessage.success(`综合案例已创建（#${r.id}）`)
    await load()
  } catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

async function remove(c: capstoneApi.CapstoneCaseView) {
  try {
    await ElMessageBox.confirm(`确认删除综合案例「${c.title}」？（软删，底层会计案例保留）`, '删除确认', { type: 'warning' })
  } catch { return }
  busy.value = true
  try { await capstoneApi.deleteCapstoneCase(c.id); ElMessage.success('已删除'); await load() }
  catch (e) { ElMessage.error(errMsg(e)) } finally { busy.value = false }
}

onMounted(load)
</script>

<template>
  <div v-loading="busy">
    <el-card style="margin-bottom:14px">
      <template #header>
        <b>综合案例库</b>
        <el-button size="small" style="float:right" @click="load">刷新</el-button>
      </template>
      <el-table :data="cases" stripe size="small">
        <el-table-column prop="id" label="#" width="64" />
        <el-table-column prop="title" label="案例标题" min-width="220" />
        <el-table-column label="行业" width="90"><template #default="{ row }">{{ industryLabel[row.industry] ?? row.industry }}</template></el-table-column>
        <el-table-column prop="period" label="期间" width="100" />
        <el-table-column label="业务笔数" width="90"><template #default="{ row }">{{ row.eventCount }}</template></el-table-column>
        <el-table-column label="权重(会/税/析)" width="130">
          <template #default="{ row }">{{ row.accountingWeight }}/{{ row.taxWeight }}/{{ row.analysisWeight }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90">
          <template #default="{ row }"><el-button size="small" type="danger" plain @click="remove(row as capstoneApi.CapstoneCaseView)">删除</el-button></template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!busy && cases.length === 0" description="暂无综合案例，下方新建" :image-size="60" />
    </el-card>

    <el-card>
      <template #header><b>新建综合案例</b><span class="hint">行业无关：industry 为字段（工业/商业/服务业，受 COA 模板约束）</span></template>

      <el-form :model="form" label-width="92px" size="small">
        <el-row :gutter="12">
          <el-col :span="8"><el-form-item label="案例标题"><el-input v-model="form.title" placeholder="如 商业企业整月综合实训" /></el-form-item></el-col>
          <el-col :span="4"><el-form-item label="行业">
            <el-select v-model="form.industry">
              <el-option label="工业 MANUFACTURING" value="MANUFACTURING" />
              <el-option label="商业 COMMERCE" value="COMMERCE" />
              <el-option label="服务业 SERVICE" value="SERVICE" />
            </el-select>
          </el-form-item></el-col>
          <el-col :span="4"><el-form-item label="期间"><el-input v-model="form.period" placeholder="2026-06" /></el-form-item></el-col>
          <el-col :span="4"><el-form-item label="难度"><el-input v-model="form.difficulty" placeholder="★★" /></el-form-item></el-col>
          <el-col :span="4"><el-form-item label="模式">
            <el-select v-model="form.mode"><el-option label="练习" value="PRACTICE" /><el-option label="考核" value="EXAM" /></el-select>
          </el-form-item></el-col>
        </el-row>
        <el-form-item label="案例总述"><el-input v-model="form.businessDesc" type="textarea" :rows="2" placeholder="含期初建账资料" /></el-form-item>
        <el-form-item label="环节权重">
          <span class="wlbl">会计</span><el-input-number v-model="form.accountingWeight" :min="0" :max="100" size="small" controls-position="right" />
          <span class="wlbl">纳税</span><el-input-number v-model="form.taxWeight" :min="0" :max="100" size="small" controls-position="right" />
          <span class="wlbl">财务分析</span><el-input-number v-model="form.analysisWeight" :min="0" :max="100" size="small" controls-position="right" />
          <el-tag :type="stageWeightSum === 100 ? 'success' : 'danger'" size="small" style="margin-left:10px">合计 {{ stageWeightSum }}</el-tag>
        </el-form-item>
      </el-form>

      <div class="sec-h">业务事件清单（原始单据，学生据此逐笔做账）<el-button size="small" @click="addEvent">+ 加一笔</el-button></div>
      <el-table :data="events" size="small" border>
        <el-table-column label="序" width="50"><template #default="{ $index }">{{ $index + 1 }}</template></el-table-column>
        <el-table-column label="日期" width="130"><template #default="{ row }"><el-input v-model="row.eventDate" size="small" /></template></el-table-column>
        <el-table-column label="单据类型" width="130"><template #default="{ row }"><el-input v-model="row.docType" size="small" placeholder="销售发票" /></template></el-table-column>
        <el-table-column label="业务摘要"><template #default="{ row }"><el-input v-model="row.summary" size="small" /></template></el-table-column>
        <el-table-column label="金额" width="130"><template #default="{ row }"><el-input-number v-model="row.amount" :min="0" :controls="false" size="small" style="width:100%" /></template></el-table-column>
        <el-table-column label="" width="56"><template #default="{ $index }"><el-button size="small" type="danger" link @click="delEvent($index)">删</el-button></template></el-table-column>
      </el-table>

      <div class="sec-h">会计标准答案（按科目期末余额 + 方向 + 考点权重；判分基准）
        <el-button size="small" @click="addLine">+ 加一行</el-button>
        <el-tag :type="balanced ? 'success' : 'danger'" size="small" style="margin-left:10px">
          试算 借 {{ money(debitSum) }} / 贷 {{ money(creditSum) }} {{ balanced ? '✓平衡' : '✗不平' }}
        </el-tag>
        <el-tag size="small" style="margin-left:8px">考点权重合计 {{ stdWeightSum }}</el-tag>
      </div>
      <el-table :data="lines" size="small" border>
        <el-table-column label="科目编码" width="120"><template #default="{ row }"><el-input v-model="row.accountCode" size="small" placeholder="1002" /></template></el-table-column>
        <el-table-column label="科目名称"><template #default="{ row }"><el-input v-model="row.accountName" size="small" placeholder="银行存款" /></template></el-table-column>
        <el-table-column label="方向" width="100"><template #default="{ row }">
          <el-select v-model="row.direction" size="small"><el-option label="借" value="DEBIT" /><el-option label="贷" value="CREDIT" /></el-select>
        </template></el-table-column>
        <el-table-column label="期末余额" width="140"><template #default="{ row }"><el-input-number v-model="row.expectedClosing" :min="0" :controls="false" size="small" style="width:100%" /></template></el-table-column>
        <el-table-column label="权重" width="100"><template #default="{ row }"><el-input-number v-model="row.weight" :min="0" :controls="false" size="small" style="width:100%" /></template></el-table-column>
        <el-table-column label="" width="56"><template #default="{ $index }"><el-button size="small" type="danger" link @click="delLine($index)">删</el-button></template></el-table-column>
      </el-table>

      <div class="foot">
        <el-button type="primary" :disabled="!balanced" @click="submit">创建综合案例</el-button>
        <span v-if="!balanced" class="warn">标答试算不平衡，无法提交（守借贷平衡红线）</span>
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.hint { float: right; color: #9398bd; font-size: 11.5px; }
.sec-h { margin: 16px 0 8px; font-weight: 600; color: #2e2a6b; font-size: 13px; display: flex; align-items: center; gap: 10px; }
.wlbl { margin: 0 6px 0 12px; color: #5a5f86; font-size: 12.5px; }
.wlbl:first-child { margin-left: 0; }
.foot { margin-top: 16px; display: flex; align-items: center; gap: 12px; }
.warn { color: #dc2626; font-size: 12px; }
</style>
