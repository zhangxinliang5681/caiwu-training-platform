<script setup lang="ts">
// F7 科目参照（仿用友）：编码/名称模糊搜索 + 键盘上下选择 + 回车确认；只读本账套科目。
import { ref, computed, watch, nextTick } from 'vue'

export interface Acct { code?: string; name?: string; direction?: string; auxType?: string | null }

const props = defineProps<{ open: boolean; accounts: Acct[] }>()
const emit = defineEmits<{ (e: 'update:open', v: boolean): void; (e: 'select', a: Acct): void }>()

const q = ref('')
const idx = ref(0)
const inputRef = ref<HTMLInputElement | null>(null)

const list = computed(() => {
  const s = q.value.trim()
  return s ? props.accounts.filter((a) => `${a.code}${a.name}`.includes(s)) : props.accounts
})

watch(() => props.open, (v) => {
  if (v) { q.value = ''; idx.value = 0; nextTick(() => inputRef.value?.focus()) }
})
watch(list, () => { idx.value = 0 })

function move(d: number) {
  const n = list.value.length
  if (n) idx.value = (idx.value + d + n) % n
}
function confirm() {
  const a = list.value[idx.value]
  if (a) { emit('select', a); emit('update:open', false) }
}
function pick(a: Acct) { emit('select', a); emit('update:open', false) }
const dirLabel = (d?: string) => (d === 'DEBIT' ? '借' : d === 'CREDIT' ? '贷' : '')
</script>

<template>
  <el-dialog :model-value="open" @update:model-value="emit('update:open', $event)"
             title="🔍 选择会计科目（F7）" width="460px" class="f7-dlg">
    <input ref="inputRef" v-model="q" class="f7-search" placeholder="输入编码 / 名称 搜索…（↑↓ 选择，回车确认）"
           @keydown.down.prevent="move(1)" @keydown.up.prevent="move(-1)" @keydown.enter.prevent="confirm" />
    <div class="f7-list">
      <div v-for="(a, i) in list" :key="a.code" class="f7-row" :class="{ on: i === idx }"
           @click="pick(a)" @mouseenter="idx = i">
        <span class="f7-code">{{ a.code }}</span>
        <span class="f7-name">{{ a.name }}</span>
        <span class="f7-dir">{{ dirLabel(a.direction) }}</span>
        <span v-if="a.auxType" class="f7-aux">{{ a.auxType }}</span>
      </div>
      <div v-if="list.length === 0" class="f7-empty">无匹配科目</div>
    </div>
  </el-dialog>
</template>

<style scoped>
.f7-search { width: 100%; border: 1px solid #bcd3ee; border-radius: 6px; padding: 7px 10px; font-size: 13px; outline: none; }
.f7-search:focus { border-color: #0a4a8f; }
.f7-list { margin-top: 8px; max-height: 360px; overflow: auto; border: 1px solid #dde8f4; border-radius: 6px; }
.f7-row { display: flex; gap: 10px; align-items: center; padding: 6px 12px; font-size: 13px; cursor: pointer; border-bottom: 1px solid #eef3f9; }
.f7-row.on { background: #eaf2fb; }
.f7-code { color: #888; width: 56px; font-variant-numeric: tabular-nums; }
.f7-name { flex: 1; color: #1a3a60; }
.f7-dir { color: #5a6678; width: 24px; text-align: center; }
.f7-aux { font-size: 11px; color: #d97706; }
.f7-empty { padding: 18px; text-align: center; color: #aab6c8; font-size: 13px; }
</style>
