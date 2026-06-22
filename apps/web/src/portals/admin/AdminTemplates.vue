<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { catalogApi } from '@/modules/accounting'
import { errMsg } from '@/shared/utils/apiError'

const tab = ref('coa')
const industry = ref('MANUFACTURING')
const coa = ref<Awaited<ReturnType<typeof catalogApi.coaTemplates>>>([])
const cf = ref<Awaited<ReturnType<typeof catalogApi.cashFlowItems>>>([])
const err = ref('')

const elementLabel: Record<string, string> = {
  ASSET: '资产', LIABILITY: '负债', EQUITY: '权益', REVENUE: '收入', EXPENSE: '费用',
}
const activityLabel: Record<string, string> = { OPERATING: '经营', INVESTING: '投资', FINANCING: '筹资' }

async function loadCoa() {
  try { coa.value = await catalogApi.coaTemplates(industry.value) } catch (e) { err.value = errMsg(e) }
}
async function loadCf() {
  try { cf.value = await catalogApi.cashFlowItems() } catch (e) { err.value = errMsg(e) }
}
onMounted(() => { loadCoa(); loadCf() })
</script>

<template>
  <el-card>
    <template #header><b>科目模板 / 字典</b></template>
    <el-tabs v-model="tab">
      <el-tab-pane label="科目模板" name="coa">
        <el-radio-group v-model="industry" @change="loadCoa" style="margin-bottom:12px">
          <el-radio-button label="MANUFACTURING">工业</el-radio-button>
          <el-radio-button label="COMMERCE">商业</el-radio-button>
          <el-radio-button label="SERVICE">服务业</el-radio-button>
        </el-radio-group>
        <el-table :data="coa" stripe max-height="460">
          <el-table-column prop="code" label="编码" width="90" />
          <el-table-column prop="name" label="科目名称" min-width="180" />
          <el-table-column label="要素" width="90">
            <template #default="{ row }">{{ elementLabel[row.element] ?? row.element }}</template>
          </el-table-column>
          <el-table-column prop="direction" label="方向" width="90" />
          <el-table-column label="辅助核算" width="110">
            <template #default="{ row }">{{ row.auxType ?? '—' }}</template>
          </el-table-column>
          <el-table-column prop="industry" label="来源" width="120" />
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="现金流量项目" name="cf">
        <el-table :data="cf" stripe max-height="460">
          <el-table-column prop="code" label="编码" width="90" />
          <el-table-column prop="name" label="项目" min-width="280" />
          <el-table-column label="活动" width="100">
            <template #default="{ row }">{{ activityLabel[row.activity] ?? row.activity }}</template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>
    <p v-if="err" style="color:#dc2626">{{ err }}</p>
  </el-card>
</template>
