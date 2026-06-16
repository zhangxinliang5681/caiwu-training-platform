<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { trainingApi } from '@/modules/training'

const router = useRouter()
const count = ref(0)
onMounted(async () => { try { count.value = (await trainingApi.listTasks()).length } catch { /* ignore */ } })
</script>

<template>
  <el-card>
    <template #header><b>教师工作台</b></template>
    <el-statistic title="已发布实训任务" :value="count" />
    <el-divider />
    <el-space wrap>
      <el-button type="primary" @click="router.push('/teacher/tasks')">发布/管理任务</el-button>
      <el-button @click="router.push('/teacher/grading')">批改复核</el-button>
      <el-button @click="router.push('/teacher/stats')">成绩统计</el-button>
    </el-space>
  </el-card>
</template>
