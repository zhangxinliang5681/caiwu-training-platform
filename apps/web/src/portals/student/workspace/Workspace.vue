<script setup lang="ts">
// ★实训操作工作区（应用内应用）：双区布局 + 步骤导航(建账→凭证→审核→记账→结转→报表→申报)。
// 组合 accounting/tax/training 域组件；练习/考核模式上下文。S2/S3 实现。
</script>

<template>
  <div class="workspace">
    <header class="task-bar">实训操作工作区（占位）</header>
    <nav class="steps">建账 › 填制凭证 › 审核 › 记账 › 期末结转 › 出报表 › 纳税申报</nav>
    <section class="body">
      <aside class="materials">实训资料区（原始单据/任务清单）</aside>
      <main class="op-area">仿真操作区（凭证录入 / 账簿 / 报表 / 申报）</main>
    </section>
  </div>
</template>
