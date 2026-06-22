<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { teachingApi, type CreateCaseRequest } from '@/modules/teaching'
import { errMsg } from '@/shared/utils/apiError'

type Case = Awaited<ReturnType<typeof teachingApi.listCases>>[number]
const cases = ref<Case[]>([])
const loading = ref(false)
const dialog = ref(false)
const saving = ref(false)
const industryLabel: Record<string, string> = { MANUFACTURING: '工业', COMMERCE: '商业', SERVICE: '服务业' }

const form = reactive({ title: '', industry: 'MANUFACTURING', difficulty: '★★', period: '2026-03', mode: 'PRACTICE', businessDesc: '' })
interface LineRow { accountCode: string; accountName: string; direction: 'DEBIT' | 'CREDIT'; expectedClosing: number | null; weight: number }
const blank = (): LineRow => ({ accountCode: '', accountName: '', direction: 'DEBIT', expectedClosing: null, weight: 10 })
const lines = ref<LineRow[]>([blank()])

async function load() {
  loading.value = true
  try { cases.value = await teachingApi.listCases() } finally { loading.value = false }
}
function openNew() {
  Object.assign(form, { title: '', industry: 'MANUFACTURING', difficulty: '★★', period: '2026-03', mode: 'PRACTICE', businessDesc: '' })
  lines.value = [blank()]
  dialog.value = true
}
async function save() {
  if (!form.title.trim()) { ElMessage.warning('请填案例标题'); return }
  const valid = lines.value.filter(l => l.accountCode.trim() && (l.expectedClosing ?? 0) !== 0 && l.weight > 0)
  if (valid.length === 0) { ElMessage.warning('至少录一条标准答案'); return }
  const body: CreateCaseRequest = {
    ...form,
    lines: valid.map(l => ({
      accountCode: l.accountCode.trim(), accountName: l.accountName.trim() || l.accountCode.trim(),
      direction: l.direction, expectedClosing: l.expectedClosing as number, weight: l.weight,
    })),
  }
  saving.value = true
  try { await teachingApi.createCase(body); ElMessage.success('案例已保存'); dialog.value = false; load() }
  catch (e) { ElMessage.error(errMsg(e)) } finally { saving.value = false }
}
async function publish(row: Case) {
  try {
    const r = await teachingApi.publishCase(row.id!)
    ElMessage.success(`已发布为实训任务 #${r?.id}（标准答案随发布生效）`)
  } catch (e) { ElMessage.error(errMsg(e)) }
}
onMounted(load)
</script>

<template>
  <el-card v-loading="loading">
    <template #header>
      <b>题库 / 案例库</b>
      <span style="color:#909399;font-size:12px;margin-left:10px">可复用案例（含标准答案模板），一键发布为实训任务</span>
      <el-button type="primary" size="small" style="float:right" @click="openNew">+ 新建案例</el-button>
    </template>
    <el-table :data="cases" stripe>
      <el-table-column prop="id" label="#" width="60" />
      <el-table-column prop="title" label="案例标题" min-width="200" />
      <el-table-column label="行业" width="80"><template #default="{ row }">{{ industryLabel[row.industry] ?? row.industry }}</template></el-table-column>
      <el-table-column prop="difficulty" label="难度" width="80" />
      <el-table-column prop="period" label="期间" width="100" />
      <el-table-column label="默认模式" width="90"><template #default="{ row }"><el-tag size="small" :type="row.mode === 'EXAM' ? 'danger' : 'warning'">{{ row.mode === 'EXAM' ? '考核' : '练习' }}</el-tag></template></el-table-column>
      <el-table-column prop="lineCount" label="考点数" width="80" />
      <el-table-column label="操作" width="120"><template #default="{ row }"><el-button size="small" type="primary" @click="publish(row)">发布为任务</el-button></template></el-table-column>
    </el-table>
    <el-empty v-if="!loading && cases.length === 0" description="还没有案例，点右上新建" />

    <el-dialog v-model="dialog" title="新建案例" width="640px">
      <el-form label-width="76px">
        <el-form-item label="标题"><el-input v-model="form.title" placeholder="如：工业企业会计综合实训(3月)" /></el-form-item>
        <el-form-item label="行业">
          <el-select v-model="form.industry" style="width:140px"><el-option label="工业" value="MANUFACTURING" /><el-option label="商业" value="COMMERCE" /><el-option label="服务业" value="SERVICE" /></el-select>
          <span style="margin:0 8px">难度</span><el-input v-model="form.difficulty" style="width:90px" />
          <span style="margin:0 8px">期间</span><el-input v-model="form.period" style="width:100px" />
        </el-form-item>
        <el-form-item label="默认模式">
          <el-radio-group v-model="form.mode"><el-radio-button label="PRACTICE">练习</el-radio-button><el-radio-button label="EXAM">考核</el-radio-button></el-radio-group>
        </el-form-item>
        <el-form-item label="业务描述"><el-input v-model="form.businessDesc" type="textarea" :rows="2" placeholder="做题依据 / 业务背景" /></el-form-item>
        <el-form-item label="标准答案">
          <div style="width:100%">
            <el-table :data="lines" size="small" border>
              <el-table-column label="科目编码" width="120"><template #default="{ row }"><el-input v-model="row.accountCode" placeholder="1001" /></template></el-table-column>
              <el-table-column label="科目名称" min-width="130"><template #default="{ row }"><el-input v-model="row.accountName" placeholder="库存现金" /></template></el-table-column>
              <el-table-column label="方向" width="100"><template #default="{ row }"><el-select v-model="row.direction"><el-option label="借" value="DEBIT" /><el-option label="贷" value="CREDIT" /></el-select></template></el-table-column>
              <el-table-column label="标准期末" width="140"><template #default="{ row }"><el-input v-model.number="row.expectedClosing" type="number" placeholder="0.00" /></template></el-table-column>
              <el-table-column label="权重" width="90"><template #default="{ row }"><el-input v-model.number="row.weight" type="number" /></template></el-table-column>
              <el-table-column width="50"><template #default="{ $index }"><el-button link type="danger" @click="lines.splice($index, 1)">删</el-button></template></el-table-column>
            </el-table>
            <el-button size="small" style="margin-top:6px" @click="lines.push(blank())">+ 增加考点</el-button>
          </div>
        </el-form-item>
      </el-form>
      <template #footer><el-button @click="dialog = false">取消</el-button><el-button type="primary" :loading="saving" @click="save">保存案例</el-button></template>
    </el-dialog>
  </el-card>
</template>
