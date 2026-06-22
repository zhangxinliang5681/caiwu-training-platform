<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { catalogApi } from '@/modules/accounting'
import { errMsg } from '@/shared/utils/apiError'

const router = useRouter()
const setCount = ref<number | null>(null)
const err = ref('')

onMounted(async () => {
  try { setCount.value = (await catalogApi.listAccountSets()).length } catch (e) { err.value = errMsg(e) }
})
</script>

<template>
  <el-card>
    <template #header><b>管理工作台</b></template>
    <el-row :gutter="16">
      <el-col :span="8">
        <el-statistic title="账套总数" :value="setCount ?? 0" />
      </el-col>
    </el-row>
    <el-divider />
    <el-space wrap>
      <el-button @click="router.push('/admin/account-sets')">账套管理</el-button>
      <el-button @click="router.push('/admin/templates')">科目模板 / 字典</el-button>
      <el-button @click="router.push('/admin/users')">用户管理</el-button>
    </el-space>
    <p v-if="err" style="color:#dc2626">{{ err }}</p>
  </el-card>
</template>
