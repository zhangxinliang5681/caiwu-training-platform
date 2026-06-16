<script setup lang="ts">
import { useRoute } from 'vue-router'
const route = useRoute()
</script>

<template>
  <el-card>
    <template #header><b>{{ route.meta.title ?? '页面' }}</b></template>
    <el-empty :description="`「${route.meta.title}」建设中（骨架已就位，功能后续切片实现）`" />
  </el-card>
</template>
