<script setup lang="ts">
import { ElConfigProvider } from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import DevToolbar from '@/shared/ui/DevToolbar.vue'
</script>

<template>
  <el-config-provider :locale="zhCn">
    <router-view />
    <DevToolbar />
  </el-config-provider>
</template>
