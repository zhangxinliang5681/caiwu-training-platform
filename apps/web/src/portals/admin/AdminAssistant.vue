<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { assistantApi, TOOL_LABEL } from '@/modules/assistant'
import type {
  AssistantConfigView, AssistantUsageView, ConversationSummaryView, AssistantMessageView,
  AssistantModelView, AssistantModelRequest,
} from '@/modules/assistant'

// S10c 加固：智能助教额度/开关配置 + 会话审计查看 + token 用量（仅管理员）。
// 全部走 /api/admin/assistant/**（ROLE_ADMIN）；裸 fetch，不经生成 SDK。

const ROLE_LABEL: Record<string, string> = { STUDENT: '学生', TEACHER: '教师', ADMIN: '管理员' }
const STATUS_META: Record<string, { label: string; type: 'success' | 'danger' | 'warning' | 'info' }> = {
  OK: { label: '成功', type: 'success' },
  DENIED: { label: '拒绝', type: 'danger' },
  FAILED: { label: '失败', type: 'warning' },
}

const config = ref<AssistantConfigView | null>(null)
const usage = ref<AssistantUsageView | null>(null)
const savingCfg = ref(false)
const enabled = ref(true)
const quota = ref(50)

const userFilter = ref<number | undefined>(undefined)
const convs = ref<ConversationSummaryView[]>([])
const loadingConvs = ref(false)

const drawer = ref(false)
const drawerTitle = ref('')
const msgs = ref<AssistantMessageView[]>([])
const loadingMsgs = ref(false)

async function loadConfig() {
  try {
    config.value = await assistantApi.adminGetConfig()
    enabled.value = config.value.enabled
    quota.value = config.value.dailyMessageQuota
  } catch (e: any) { ElMessage.error('加载配置失败：' + (e?.message ?? e)) }
}

async function loadUsage() {
  try { usage.value = await assistantApi.adminUsage() }
  catch (e: any) { ElMessage.error('加载用量失败：' + (e?.message ?? e)) }
}

async function saveConfig() {
  savingCfg.value = true
  try {
    config.value = await assistantApi.adminUpdateConfig({ enabled: enabled.value, dailyMessageQuota: quota.value })
    ElMessage.success('已保存')
  } catch (e: any) {
    ElMessage.error('保存失败：' + (e?.message ?? e))
  } finally { savingCfg.value = false }
}

async function loadConvs() {
  loadingConvs.value = true
  try { convs.value = await assistantApi.adminConversations(userFilter.value || undefined, 100) }
  catch (e: any) { ElMessage.error('加载会话失败：' + (e?.message ?? e)) }
  finally { loadingConvs.value = false }
}

async function openConv(row: ConversationSummaryView) {
  drawer.value = true
  drawerTitle.value = `会话 #${row.conversationId} · ${ROLE_LABEL[row.role] ?? row.role} ${row.userId}`
  loadingMsgs.value = true
  msgs.value = []
  try { msgs.value = await assistantApi.adminMessages(row.conversationId) }
  catch (e: any) { ElMessage.error('加载消息失败：' + (e?.message ?? e)) }
  finally { loadingMsgs.value = false }
}

// —— 模型自助配置（S10d）——
const PROVIDERS = [
  { value: 'mock', label: 'Mock（本地桩 · 无需密钥）' },
  { value: 'anthropic', label: 'Anthropic（Claude）' },
  { value: 'openai', label: 'OpenAI 兼容（DashScope/DeepSeek/Kimi 等国产）' },
]
const models = ref<AssistantModelView[]>([])
const loadingModels = ref(false)
const modelDialog = ref(false)
const savingModel = ref(false)
const editingId = ref<number | null>(null)
const form = reactive<AssistantModelRequest>({
  label: '', provider: 'openai', modelId: '', baseUrl: '', apiKey: '', active: false,
})

async function loadModels() {
  loadingModels.value = true
  try { models.value = await assistantApi.adminModels() }
  catch (e: any) { ElMessage.error('加载模型失败：' + (e?.message ?? e)) }
  finally { loadingModels.value = false }
}

function openCreate() {
  editingId.value = null
  Object.assign(form, { label: '', provider: 'openai', modelId: '', baseUrl: '', apiKey: '', active: false })
  modelDialog.value = true
}
function openEdit(m: AssistantModelView | any) {
  editingId.value = m.id
  Object.assign(form, {
    label: m.label ?? '', provider: m.provider, modelId: m.modelId,
    baseUrl: m.baseUrl ?? '', apiKey: '', active: m.active,
  })
  modelDialog.value = true
}

async function saveModel() {
  if (!form.modelId?.trim()) { ElMessage.warning('请填写模型 id'); return }
  savingModel.value = true
  try {
    const req: AssistantModelRequest = {
      label: form.label || null, provider: form.provider, modelId: form.modelId,
      baseUrl: form.baseUrl || null, active: form.active,
      apiKey: form.apiKey ? form.apiKey : null,   // 留空=保持原密钥不变
    }
    if (editingId.value == null) await assistantApi.adminCreateModel(req)
    else await assistantApi.adminUpdateModel(editingId.value, req)
    ElMessage.success('已保存')
    modelDialog.value = false
    await loadModels()
  } catch (e: any) {
    ElMessage.error('保存失败：' + (e?.message ?? e))
  } finally { savingModel.value = false }
}

async function activateModel(m: AssistantModelView | any) {
  try { await assistantApi.adminActivateModel(m.id); await loadModels(); ElMessage.success(`已启用：${m.modelId}`) }
  catch (e: any) { ElMessage.error('启用失败：' + (e?.message ?? e)) }
}
async function deleteModel(m: AssistantModelView | any) {
  try {
    await ElMessageBox.confirm(`确定删除模型「${m.label || m.modelId}」？`, '删除确认', { type: 'warning' })
    await assistantApi.adminDeleteModel(m.id); await loadModels(); ElMessage.success('已删除')
  } catch (e: any) { if (e !== 'cancel') ElMessage.error('删除失败：' + (e?.message ?? e)) }
}

function fmtTime(s?: string) { return s ? s.replace('T', ' ').slice(0, 19) : '' }
function statusMeta(s?: string) { return STATUS_META[s ?? ''] ?? { label: s ?? '—', type: 'info' as const } }
function refsLabel(refs?: string | null) {
  if (!refs) return ''
  return refs.split(',').filter(Boolean).map(r => TOOL_LABEL[r] ?? r).join('、')
}

onMounted(() => { loadConfig(); loadUsage(); loadConvs(); loadModels() })
</script>

<template>
  <div class="wrap">
    <el-card>
      <template #header><b>智能助教 · 配额与开关</b>
        <span class="hint">管理员可配 · 旁路裁决不阻塞主流程</span></template>
      <el-alert type="info" :closable="false" show-icon style="margin-bottom:14px"
        title="额度/开关（S10c 加固）"
        description="关闭总开关后本校学生发起助教请求将被直接拒绝；每日额度按每学生「已应答」消息计，封顶模型调用成本。跨会话并发限流需 Redis，待其落地补。" />
      <el-form inline>
        <el-form-item label="总开关">
          <el-switch v-model="enabled" active-text="开启" inactive-text="关闭" inline-prompt />
        </el-form-item>
        <el-form-item label="每生每日上限">
          <el-input-number v-model="quota" :min="0" :max="100000" :step="10" />
          <span class="hint" style="margin-left:8px">0 = 不限</span>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="savingCfg" @click="saveConfig">保存</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card>
      <template #header>
        <b>模型配置</b><span class="hint">可注册多个模型，启用其一，运行时按本校路由 · 密钥加密入库，永不回显明文</span>
        <el-button type="primary" size="small" style="float:right" @click="openCreate">+ 添加模型</el-button>
      </template>
      <el-alert type="warning" :closable="false" show-icon style="margin-bottom:12px"
        title="密钥安全"
        description="api-key 经 AES-GCM 加密后入库（主密钥走环境变量），列表/编辑只显示掩码、永不回显明文；编辑时密钥留空=保持原密钥不变。未配置或未启用任何模型时回退默认 Mock（无需密钥）。" />
      <el-table :data="models" stripe v-loading="loadingModels">
        <el-table-column label="启用" width="76">
          <template #default="{ row }">
            <el-tag v-if="row.active" type="success" size="small">使用中</el-tag>
            <el-button v-else size="small" text @click="activateModel(row)">启用</el-button>
          </template>
        </el-table-column>
        <el-table-column prop="label" label="名称" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.label || '—' }}</template>
        </el-table-column>
        <el-table-column prop="provider" label="厂商" width="110" />
        <el-table-column prop="modelId" label="模型 id" min-width="150" show-overflow-tooltip />
        <el-table-column prop="baseUrl" label="端点" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.baseUrl || '默认' }}</template>
        </el-table-column>
        <el-table-column label="密钥" width="130">
          <template #default="{ row }">{{ row.keyMasked }}</template>
        </el-table-column>
        <el-table-column label="操作" width="120">
          <template #default="{ row }">
            <el-button size="small" text @click="openEdit(row)">编辑</el-button>
            <el-button size="small" text type="danger" @click="deleteModel(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>暂无模型配置 · 运行时回退默认 Mock</template>
      </el-table>
    </el-card>

    <el-card v-if="usage">
      <template #header><b>用量汇总</b><span class="hint">本校累计 · token 仅成功消息计</span></template>
      <div class="stats">
        <div class="stat"><div class="n">{{ usage.messageCount }}</div><div class="l">消息总数</div></div>
        <div class="stat"><div class="n">{{ usage.promptTokens }}</div><div class="l">提示 token</div></div>
        <div class="stat"><div class="n">{{ usage.completionTokens }}</div><div class="l">生成 token</div></div>
        <div class="stat"><div class="n warn">{{ usage.failedCount }}</div><div class="l">失败</div></div>
        <div class="stat"><div class="n danger">{{ usage.deniedCount }}</div><div class="l">拒绝(防作弊留痕)</div></div>
      </div>
    </el-card>

    <el-card>
      <template #header><b>会话审计</b><span class="hint">可查任意学生的助教会话 · 含取数留痕</span></template>
      <div class="filters">
        <el-input v-model.number="userFilter" placeholder="按用户 id 过滤" clearable style="width:200px" />
        <el-button @click="userFilter = undefined; loadConvs()">全部</el-button>
        <el-button type="primary" :loading="loadingConvs" @click="loadConvs">查询</el-button>
      </div>
      <el-table :data="convs" stripe v-loading="loadingConvs" @row-click="openConv" class="clickable">
        <el-table-column label="时间" width="170"><template #default="{ row }">{{ fmtTime(row.createdAt) }}</template></el-table-column>
        <el-table-column prop="userId" label="用户" width="130" />
        <el-table-column label="角色" width="90">
          <template #default="{ row }"><el-tag size="small" effect="plain">{{ ROLE_LABEL[row.role] ?? row.role }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="title" label="会话(首问)" min-width="220" show-overflow-tooltip />
        <el-table-column label="模式" width="90">
          <template #default="{ row }">{{ row.modeAtAsk || '—' }}</template>
        </el-table-column>
        <el-table-column prop="messageCount" label="消息" width="80" />
        <el-table-column label="token(提示/生成)" width="140">
          <template #default="{ row }">{{ row.promptTokens }} / {{ row.completionTokens }}</template>
        </el-table-column>
        <template #empty>暂无会话</template>
      </el-table>
      <p class="foot">共 {{ convs.length }} 个会话 · 点击行查看消息明细（最近 100）</p>
    </el-card>

    <el-drawer v-model="drawer" :title="drawerTitle" direction="rtl" size="520px">
      <div v-loading="loadingMsgs" class="msgs">
        <div v-for="m in msgs" :key="m.id" class="msg" :class="m.sender === 'USER' ? 'user' : 'asst'">
          <div class="meta">
            <span>{{ m.sender === 'USER' ? '学生' : '助教' }}</span>
            <el-tag v-if="m.sender !== 'USER'" size="small" :type="statusMeta(m.status).type">{{ statusMeta(m.status).label }}</el-tag>
            <span class="t">{{ fmtTime(m.createdAt) }}</span>
          </div>
          <div class="body">{{ m.content }}</div>
          <div v-if="refsLabel(m.groundingRefs)" class="refs">引用：{{ refsLabel(m.groundingRefs) }}</div>
          <div v-if="m.errorCode" class="err">{{ m.errorCode }}</div>
          <div v-if="m.sender !== 'USER' && (m.promptTokens || m.completionTokens)" class="tok">
            token {{ m.promptTokens }}/{{ m.completionTokens }}<span v-if="m.model"> · {{ m.model }}</span>
          </div>
        </div>
        <p v-if="!loadingMsgs && !msgs.length" class="foot">无消息</p>
      </div>
    </el-drawer>

    <el-dialog v-model="modelDialog" :title="editingId == null ? '添加模型' : '编辑模型'" width="520px">
      <el-form label-width="92px">
        <el-form-item label="名称">
          <el-input v-model="form.label" placeholder="便于辨认，如「DeepSeek 生产」" />
        </el-form-item>
        <el-form-item label="厂商">
          <el-select v-model="form.provider" style="width:100%">
            <el-option v-for="p in PROVIDERS" :key="p.value" :label="p.label" :value="p.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="模型 id">
          <el-input v-model="form.modelId" placeholder="如 claude-sonnet-4-6 / deepseek-chat / mock" />
        </el-form-item>
        <el-form-item v-if="form.provider !== 'mock'" label="端点 base-url">
          <el-input v-model="form.baseUrl" placeholder="留空用默认；国产/内网填厂商兼容端点" />
        </el-form-item>
        <el-form-item v-if="form.provider !== 'mock'" label="API Key">
          <el-input v-model="form.apiKey" type="password" show-password
            :placeholder="editingId == null ? '密钥（加密入库，不回显）' : '留空=保持原密钥不变'" />
        </el-form-item>
        <el-form-item label="立即启用">
          <el-switch v-model="form.active" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="modelDialog = false">取消</el-button>
        <el-button type="primary" :loading="savingModel" @click="saveModel">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.wrap { display: flex; flex-direction: column; gap: 14px; }
.hint { color: #909399; font-size: 12px; margin-left: 10px; }
.filters { display: flex; gap: 10px; flex-wrap: wrap; margin-bottom: 12px; }
.foot { margin-top: 10px; font-size: 12px; color: var(--muted, #909399); }
.clickable :deep(tr) { cursor: pointer; }
.stats { display: flex; gap: 26px; flex-wrap: wrap; }
.stat { text-align: center; min-width: 96px; }
.stat .n { font-size: 24px; font-weight: 700; }
.stat .n.warn { color: #e6a23c; }
.stat .n.danger { color: #f56c6c; }
.stat .l { font-size: 12px; color: #909399; margin-top: 4px; }
.msgs { display: flex; flex-direction: column; gap: 12px; }
.msg { border-radius: 8px; padding: 10px 12px; }
.msg.user { background: #ecf5ff; }
.msg.asst { background: #f4f4f5; }
.msg .meta { display: flex; align-items: center; gap: 8px; font-size: 12px; color: #606266; margin-bottom: 4px; }
.msg .meta .t { margin-left: auto; color: #c0c4cc; }
.msg .body { white-space: pre-wrap; font-size: 14px; }
.msg .refs { margin-top: 6px; font-size: 12px; color: #409eff; }
.msg .err { margin-top: 6px; font-size: 12px; color: #f56c6c; }
.msg .tok { margin-top: 6px; font-size: 11px; color: #c0c4cc; }
</style>
