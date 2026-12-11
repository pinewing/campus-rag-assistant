<template>
  <div class="page">
    <el-card v-if="!user" class="login-card">
      <h2 class="title">校园 AI 助教（RAG）</h2>
      <div class="subtitle">学生端 · 教师端 · 后台管理端</div>

      <div class="portal-picker">
        <div v-for="p in portals" :key="p.key" :class="['portal-item', { active: portal === p.key }]" @click="pickPortal(p.key)">
          <div class="portal-name">{{ p.label }}</div>
          <div class="portal-desc">{{ p.desc }}</div>
        </div>
      </div>

      <el-tabs v-model="activeTab">
        <el-tab-pane :label="portalInfo.loginLabel" name="login">
          <el-form @submit.prevent>
            <el-form-item>
              <el-input v-model="form.username" :placeholder="portalInfo.accountPlaceholder" />
            </el-form-item>
            <el-form-item>
              <el-input v-model="form.password" type="password" placeholder="密码" show-password />
            </el-form-item>
            <el-button type="primary" class="full" :loading="loading" @click="doLogin">
              进入{{ portalInfo.label }}
            </el-button>
          </el-form>
          <div class="demo">
            演示账号：{{ portalInfo.demo }}；不同入口不能混用，账号角色不符会被拒绝。
          </div>
        </el-tab-pane>
        <el-tab-pane v-if="portal === 'student'" label="学生注册" name="register">
          <el-form @submit.prevent>
            <el-form-item>
              <el-input v-model="form.username" placeholder="用户名（3-20 字符）" />
            </el-form-item>
            <el-form-item>
              <el-input v-model="form.password" type="password" placeholder="密码（6-20 字符）" show-password />
            </el-form-item>
            <el-button type="primary" class="full" :loading="loading" @click="doRegister">注册学生账号</el-button>
          </el-form>
          <div class="demo">教师账号和管理员账号不开放注册，由后台管理端创建。</div>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <div v-else class="main">
      <div class="topbar">
        <span class="brand">校园 AI 助教<span class="portal-badge">{{ portalLabel(user.role) }}</span></span>
        <div class="topbar-right">
          <el-tag size="small" type="info">{{ roleText(user.role) }}</el-tag>
          <span>你好，{{ user.username }}</span>
          <el-button size="small" @click="logout">退出</el-button>
        </div>
      </div>

      <el-menu :default-active="nav" mode="horizontal" class="nav" @select="onNav">
        <el-menu-item v-for="m in menus" :key="m.key" :index="m.key">{{ m.label }}</el-menu-item>
      </el-menu>

      <!-- 智能问答 -->
      <div v-if="nav === 'chat'" class="panel">
        <div ref="chatBox" class="chat-box">
          <div v-if="!messages.length" class="welcome">
            <div class="welcome-title">可以这样问我</div>
            <div class="chips">
              <el-tag v-for="t in sampleQuestions" :key="t" class="chip" @click="askQuick(t)">{{ t }}</el-tag>
            </div>
            <div class="hint">
              回答优先引用课程资料；资料没有覆盖时，会用系统内置的计算机基础概念回答；都没有时才给出兜底提示。
            </div>
          </div>
          <div v-for="(m, i) in messages" :key="i" :class="['msg', m.role]">
            <div class="bubble">{{ m.text }}</div>
            <div v-if="m.sources && m.sources.length" class="sources">
              <div class="source-title">参考来源：</div>
              <div v-for="s in m.sources" :key="s.chunkId" class="source-item">
                {{ s.locator || ('《' + s.title + '》片段 #' + (s.chunkIndex + 1)) }}
              </div>
            </div>
            <div v-if="m.role === 'assistant' && m.qaId" class="msg-actions">
              <span class="hint">这条回答：</span>
              <el-button size="small" text :type="m.rating === 1 ? 'primary' : ''" @click="rate(m, 1)">👍 有用</el-button>
              <el-button size="small" text :type="m.rating === -1 ? 'danger' : ''" @click="rate(m, -1)">👎 没用</el-button>
              <el-button size="small" text :disabled="m.handoff" @click="handoff(m)">
                {{ m.handoff ? '已转人工' : '转人工' }}
              </el-button>
            </div>
          </div>
          <div class="chat-input">
            <el-input v-model="question" placeholder="输入你的问题，回车发送（输入法选字时回车不会发送）"
              @keydown.enter="onEnter" />
            <el-button type="primary" :loading="sending" @click="send">发送</el-button>
          </div>
        </div>
      </div>

      <!-- 学习中心 -->
      <LearnCenter v-else-if="nav === 'learn'" />

      <!-- 教师工作台 -->
      <TeachPanel v-else-if="nav === 'teach'" />

      <!-- 校园服务 -->
      <CampusService v-else-if="nav === 'campus'" :is-admin="user.role !== 'student'" />

      <!-- 科研写作 -->
      <ResearchPanel v-else-if="nav === 'research'" />

      <!-- 课程资料 -->
      <div v-else-if="nav === 'docs'" class="panel">
        <el-upload v-if="user.role !== 'student'" :auto-upload="true" :http-request="onUpload" action="#" :show-file-list="false">
          <el-button type="primary">上传资料（txt / md / pdf）</el-button>
        </el-upload>
        <span class="hint">{{ user.role === 'student' ? '课程资料由教师上传、管理员审核后即可检索引用。' : '上传后需管理员在管理端审核通过，才能被检索引用。' }}</span>
        <el-table :data="docs" style="margin-top: 16px" border>
          <el-table-column prop="title" label="标题" />
          <el-table-column prop="fileName" label="文件名" />
          <el-table-column prop="uploadUser" label="上传人" />
          <el-table-column label="状态" width="110">
            <template #default="{ row }">
              <el-tag :type="tagType(row.status)">{{ statusText(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="120">
            <template #default="{ row }">
              <el-button link type="primary" @click="openChunks(row)">查看切片</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <!-- 管理端 -->
      <div v-else-if="nav === 'admin'" class="panel">
        <AdminConsole />
      </div>
    </div>

    <el-dialog v-model="chunkDialog" :title="currentDocTitle" width="600px">
      <el-timeline>
        <el-timeline-item v-for="c in chunks" :key="c.id">
          <div class="chunk-index">切片 #{{ c.chunkIndex + 1 }}</div>
          <div class="chunk-content">{{ c.content }}</div>
        </el-timeline-item>
      </el-timeline>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { api, getToken, setToken } from './api.js'
import AdminConsole from './admin/AdminConsole.vue'
import LearnCenter from './learn/LearnCenter.vue'
import TeachPanel from './teach/TeachPanel.vue'
import CampusService from './campus/CampusService.vue'
import ResearchPanel from './research/ResearchPanel.vue'

const activeTab = ref('login')
const loading = ref(false)
const form = ref({ username: '', password: '' })
const user = ref(null)
const nav = ref('chat')
const adminPane = ref('users')

const sampleQuestions = [
  '死锁产生的四个必要条件是什么？',
  'TCP 三次握手为什么不能是两次？',
  '数据库事务的 ACID 分别指什么？',
  '过拟合有哪些缓解方法？',
  '快速排序的时间复杂度是多少？'
]

const messages = ref([])
const question = ref('')
const sending = ref(false)
const chatBox = ref(null)
let lastSent = { text: '', at: 0 }

const docs = ref([])
const chunks = ref([])
const chunkDialog = ref(false)
const currentDocTitle = ref('')

const menus = computed(() => {
  const role = user.value ? user.value.role : 'student'
  if (role === 'admin') {
    // 后台管理端只保留治理功能，不混入教学/学习业务
    return [{ key: 'admin', label: '管理端' }]
  }
  if (role === 'teacher') {
    return [
      { key: 'teach', label: '教师工作台' },
      { key: 'docs', label: '课程资料' },
      { key: 'campus', label: '校园服务' },
      { key: 'research', label: '科研写作' },
      { key: 'chat', label: '答疑预览' }
    ]
  }
  return [
    { key: 'chat', label: '智能问答' },
    { key: 'learn', label: '学习中心' },
    { key: 'campus', label: '校园服务' },
    { key: 'research', label: '科研写作' },
    { key: 'docs', label: '课程资料' }
  ]
})

const portals = [
  { key: 'student', label: '学生端', desc: '答疑 · 学习中心 · 校园办事', loginLabel: '学生登录', demo: 'stu01 / 123456', accountPlaceholder: '学号或学生用户名' },
  { key: 'teacher', label: '教师端', desc: '教案 · 题库组卷 · 数据评价', loginLabel: '教师登录', demo: 'tea01 / 123456', accountPlaceholder: '教师用户名' },
  { key: 'admin', label: '后台管理端', desc: '用户 · 资料 · 问答审计', loginLabel: '管理员登录', demo: 'admin / 123456', accountPlaceholder: '管理员账号' }
]
const portal = ref('student')
const portalInfo = computed(() => portals.find(p => p.key === portal.value) || portals[0])

function pickPortal(key) {
  portal.value = key
  activeTab.value = 'login'
  form.value = { username: '', password: '' }
}

function portalLabel(r) {
  return { admin: '后台管理端', teacher: '教师端', student: '学生端' }[r] || ''
}

onMounted(async () => {
  if (getToken()) {
    try {
      user.value = await api.me()
      nav.value = user.value.role === 'admin' ? 'admin' : user.value.role === 'teacher' ? 'teach' : 'chat'
      loadDocs()
    } catch (e) {
      localStorage.removeItem('rag_token')
    }
  }
})

function roleText(r) {
  return { admin: '管理员', teacher: '教师', student: '学生' }[r] || r
}

function onNav(key) {
  nav.value = key
  if (key === 'docs') loadDocs()
}

async function doLogin() {
  loading.value = true
  try {
    const data = await api.login({ ...form.value, role: portal.value })
    setToken(data.token)
    user.value = data
    nav.value = data.role === 'admin' ? 'admin' : data.role === 'teacher' ? 'teach' : 'chat'
    ElMessage.success(`已进入${portalLabel(data.role)}`)
    loadDocs()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

async function doRegister() {
  loading.value = true
  try {
    await api.register({ ...form.value, role: 'student' })
    ElMessage.success('注册成功，请登录')
    activeTab.value = 'login'
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

function logout() {
  localStorage.removeItem('rag_token')
  user.value = null
  messages.value = []
  nav.value = 'chat'
}

/** 回车发送：输入法选字（组合输入）状态下的回车不发送，避免一句话被拆成多条。 */
function onEnter(e) {
  if (e.isComposing || e.keyCode === 229) return
  e.preventDefault()
  send()
}

function askQuick(t) {
  question.value = t
  send()
}

async function send() {
  const q = question.value.trim()
  if (!q || sending.value) return
  const now = Date.now()
  if (q === lastSent.text && now - lastSent.at < 2000) return
  lastSent = { text: q, at: now }

  messages.value.push({ role: 'user', text: q })
  question.value = ''
  sending.value = true
  scrollToBottom()
  try {
    const res = await api.ask(q, false)
    messages.value.push({ role: 'assistant', text: res.answer, sources: res.sources, qaId: res.qaId, rating: 0, handoff: false })
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    sending.value = false
    scrollToBottom()
  }
}

function scrollToBottom() {
  requestAnimationFrame(() => {
    const el = chatBox.value
    if (el) el.scrollTop = el.scrollHeight
  })
}

/** 对回答打分：1 有用 / -1 没用，用于统计满意度与差评数。 */
async function rate(m, rating) {
  if (!m.qaId || m.rating === rating) return
  try {
    await api.feedback(m.qaId, rating)
    m.rating = rating
    ElMessage.success(rating === 1 ? '已记为有用' : '已记为没用，老师会复核')
  } catch (e) {
    ElMessage.error(e.message)
  }
}

/** 转人工：标记后老师可在数据看板看到。 */
async function handoff(m) {
  if (!m.qaId || m.handoff) return
  try {
    await api.handoff(m.qaId, '学生对回答不满意，请求老师解答')
    m.handoff = true
    ElMessage.success('已转给任课老师')
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function onUpload(opt) {
  const fd = new FormData()
  fd.append('file', opt.file)
  fd.append('title', opt.file.name)
  try {
    await api.uploadDoc(fd)
    ElMessage.success('上传成功，等待管理员审核')
    loadDocs()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function loadDocs() {
  try {
    docs.value = await api.listDocs()
  } catch (e) {
    // 未登录时不提示
  }
}

async function openChunks(row) {
  currentDocTitle.value = row.title
  chunks.value = await api.listChunks(row.id)
  chunkDialog.value = true
}

function statusText(s) {
  return { pending: '待审核', approved: '已通过', rejected: '已驳回', ready: '已通过' }[s] || s
}

function tagType(s) {
  return { pending: 'warning', approved: 'success', rejected: 'danger', ready: 'success' }[s] || 'info'
}
</script>

<style scoped>
.page {
  min-height: 100vh;
  background: #f5f7fa;
  padding: 20px 24px;
}
.login-card {
  max-width: 460px;
  margin: 70px auto;
}
.title {
  text-align: center;
  margin: 4px 0 6px;
}
.subtitle {
  text-align: center;
  color: #909399;
  font-size: 13px;
  margin-bottom: 14px;
}
.full {
  width: 100%;
}
.demo {
  margin-top: 12px;
  font-size: 12px;
  color: #909399;
  line-height: 1.7;
}
.portal-picker {
  display: flex;
  gap: 8px;
  margin-bottom: 14px;
}
.portal-item {
  flex: 1;
  border: 1px solid #e4e7ed;
  border-radius: 8px;
  padding: 10px 8px;
  text-align: center;
  cursor: pointer;
  transition: all 0.15s;
  background: #fafafa;
}
.portal-item:hover {
  border-color: #a0cfff;
}
.portal-item.active {
  border-color: #409eff;
  background: #ecf5ff;
  box-shadow: 0 0 0 2px rgba(64, 158, 255, 0.12);
}
.portal-name {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
}
.portal-desc {
  font-size: 11px;
  color: #909399;
  margin-top: 4px;
  line-height: 1.5;
}
.portal-badge {
  font-size: 12px;
  font-weight: normal;
  color: #409eff;
  background: #ecf5ff;
  border-radius: 4px;
  padding: 2px 6px;
  margin-left: 8px;
  vertical-align: middle;
}
.topbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8px;
}
.topbar-right {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 14px;
  color: #606266;
}
.brand {
  font-size: 18px;
  font-weight: bold;
}
.nav {
  margin-bottom: 14px;
  background: transparent;
}
.panel {
  background: #fff;
  border-radius: 8px;
  padding: 14px 16px;
}
.chat-box {
  display: flex;
  flex-direction: column;
  min-height: 460px;
  max-height: 66vh;
  overflow-y: auto;
}
.welcome {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: center;
  align-items: center;
  gap: 10px;
  padding: 20px 0;
}
.welcome-title {
  font-size: 15px;
  color: #303133;
  font-weight: 600;
}
.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  justify-content: center;
  max-width: 620px;
}
.chip {
  cursor: pointer;
}
.hint {
  font-size: 12px;
  color: #909399;
  margin-left: 6px;
}
.msg {
  margin-bottom: 14px;
}
.bubble {
  display: inline-block;
  padding: 10px 14px;
  border-radius: 8px;
  max-width: 76%;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
}
.msg.user {
  text-align: right;
}
.msg.user .bubble {
  background: #ecf5ff;
}
.msg.assistant .bubble {
  background: #f0f9eb;
}
.sources {
  margin-top: 6px;
  font-size: 12px;
  color: #606266;
}
.source-item {
  margin-top: 2px;
}
.msg-actions {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 4px;
}
.msg-actions .hint {
  font-size: 12px;
  color: #909399;
}
.chat-input {
  display: flex;
  gap: 10px;
  margin-top: 16px;
  padding-top: 12px;
  border-top: 1px solid #ebeef5;
}
.chunk-index {
  font-weight: bold;
  margin-bottom: 4px;
}
.chunk-content {
  color: #606266;
  line-height: 1.6;
}
</style>