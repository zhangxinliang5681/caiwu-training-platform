<script setup lang="ts">
// BizClaw 智能助教聊天面板。三态：练习可答 / 考核禁用 / 交卷后精讲。
// 取数留痕（引用了哪些系统数据）以小标签展示，体现 grounding 可信。
import { ref, computed, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import { assistantApi, TOOL_LABEL } from '@/modules/assistant'
import { errMsg } from '@/shared/utils/apiError'

const props = defineProps<{
  studentTaskId?: number | null
  mode?: 'PRACTICE' | 'EXAM'
  taskStatus?: string
}>()

interface Msg { role: 'user' | 'assistant'; content: string; grounding?: string[]; denied?: boolean; failed?: boolean }

const messages = ref<Msg[]>([])
const input = ref('')
const sending = ref(false)
const streaming = ref(false)   // 首个 delta 到达后置真：隐藏"思考中"、显示逐字气泡
const conversationId = ref<number | null>(null)
const listRef = ref<HTMLElement | null>(null)

const submitted = computed(() => props.taskStatus === 'SUBMITTED' || props.taskStatus === 'GRADED')
// 考核进行中（未交卷）：本地直接禁用，连请求都不发（与后端 AssistantPolicy 一致）
const examLocked = computed(() => props.mode === 'EXAM' && !submitted.value)

const state = computed(() => {
  if (examLocked.value) return { cls: 'exam', text: '📕 考核进行中，智能助教暂不可用（交卷后可用）。' }
  if (submitted.value) return { cls: 'review', text: '🔎 已交卷：可结合判分结果讲解错在哪、如何改正。' }
  if (props.mode === 'PRACTICE') return { cls: 'practice', text: '💡 练习模式：可答疑与启发式提示（不直接给本题答案）。' }
  return { cls: 'concept', text: '🤖 概念答疑：以中国现行会计准则为准，拿不准请问老师。' }
})

async function scrollBottom() {
  await nextTick()
  if (listRef.value) listRef.value.scrollTop = listRef.value.scrollHeight
}

async function send() {
  const q = input.value.trim()
  if (!q || sending.value) return
  if (examLocked.value) { ElMessage.warning('考核进行中，助教不可用'); return }
  messages.value.push({ role: 'user', content: q })
  input.value = ''
  sending.value = true
  streaming.value = false
  await scrollBottom()

  let pushed = false
  const ensureBubble = (): Msg => {
    if (!pushed) { messages.value.push({ role: 'assistant', content: '' }); pushed = true; streaming.value = true }
    return messages.value[messages.value.length - 1]
  }
  const key = (crypto.randomUUID?.() ?? String(Date.now() + Math.random()))
  try {
    await assistantApi.askStream(
      { conversationId: conversationId.value, studentTaskId: props.studentTaskId ?? null, question: q }, key, {
        onDelta: (d) => { ensureBubble().content += d; scrollBottom() },
        onDone: (v) => {
          conversationId.value = v.conversationId
          const last = ensureBubble()
          if (!last.content) last.content = v.content
          last.grounding = v.groundingRefs
          last.denied = !v.allowed
        },
        onError: (err) => {
          const last = ensureBubble()
          last.failed = true
          if (!last.content) last.content = '助教暂时不可用，请稍后再试。'
          ElMessage.error(err.message || err.code || '助教暂时不可用')
        },
      })
  } catch (e) {
    if (!pushed) messages.value.push({ role: 'assistant', content: '助教暂时不可用，请稍后再试。', failed: true })
    ElMessage.error(errMsg(e))
  } finally {
    sending.value = false
    streaming.value = false
    await scrollBottom()
  }
}
</script>

<template>
  <div class="chat">
    <div class="state" :class="state.cls">{{ state.text }}</div>

    <div ref="listRef" class="list">
      <div v-if="!messages.length" class="empty">
        向 BizClaw 助手提问吧～<br>
        <span class="hint">例如：「这张增值税专用发票怎么做分录？」「我的现金为什么对不平？」</span>
      </div>
      <div v-for="(m, i) in messages" :key="i" class="row" :class="m.role">
        <div class="bubble" :class="{ denied: m.denied, failed: m.failed }">
          <div class="text">{{ m.content }}</div>
          <div v-if="m.grounding && m.grounding.length" class="refs">
            <span class="ref-label">引用：</span>
            <span v-for="g in m.grounding" :key="g" class="ref">{{ TOOL_LABEL[g] ?? g }}</span>
          </div>
        </div>
      </div>
      <div v-if="sending && !streaming" class="row assistant"><div class="bubble typing">助教思考中…</div></div>
    </div>

    <div class="composer">
      <el-input
        v-model="input" type="textarea" :rows="2" resize="none"
        :disabled="examLocked || sending"
        :placeholder="examLocked ? '考核进行中，助教不可用' : '问点什么…（Enter 发送，Shift+Enter 换行）'"
        @keydown.enter.exact.prevent="send" />
      <el-button type="primary" :disabled="examLocked || sending || !input.trim()" :loading="sending" @click="send">
        发送
      </el-button>
    </div>
  </div>
</template>

<style scoped>
.chat { display: flex; flex-direction: column; height: 100%; }
.state { font-size: 12px; padding: 8px 12px; border-radius: 8px; margin-bottom: 8px; }
.state.exam { background: #fef2f2; color: #b42318; border: 1px solid #f6caca; }
.state.review { background: #eef4ff; color: #1f5fc4; border: 1px solid #cfe0fb; }
.state.practice { background: #fff8ec; color: #8a5a00; border: 1px solid #f5d9a8; }
.state.concept { background: #f3f7fc; color: #5a6678; border: 1px solid #e3e8f0; }
.list { flex: 1; overflow-y: auto; padding: 4px; display: flex; flex-direction: column; gap: 10px; }
.empty { color: #90a0b8; text-align: center; margin-top: 40px; font-size: 13px; }
.empty .hint { font-size: 12px; color: #aab6c6; }
.row { display: flex; }
.row.user { justify-content: flex-end; }
.bubble { max-width: 84%; padding: 8px 11px; border-radius: 10px; font-size: 13px; line-height: 1.6; white-space: pre-wrap; word-break: break-word; }
.row.user .bubble { background: linear-gradient(90deg, #1f5fc4, #2f76d8); color: #fff; border-bottom-right-radius: 2px; }
.row.assistant .bubble { background: #f3f6fb; color: #2a3442; border: 1px solid #e3e8f0; border-bottom-left-radius: 2px; }
.bubble.denied { background: #fef2f2; color: #b42318; border-color: #f6caca; }
.bubble.failed { background: #fff7ed; color: #9a3412; border-color: #fed7aa; }
.bubble.typing { color: #90a0b8; font-style: italic; }
.refs { margin-top: 6px; display: flex; flex-wrap: wrap; gap: 4px; align-items: center; }
.ref-label { font-size: 11px; color: #90a0b8; }
.ref { font-size: 11px; background: #e8f0fe; color: #1f5fc4; border-radius: 10px; padding: 1px 8px; }
.composer { display: flex; gap: 8px; align-items: flex-end; padding-top: 8px; border-top: 1px solid #eef1f6; }
.composer :deep(.el-textarea) { flex: 1; }
</style>
