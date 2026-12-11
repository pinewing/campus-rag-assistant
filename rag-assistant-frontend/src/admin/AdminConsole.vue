<template>
  <div class="admin-console">
    <el-tabs v-model="pane">
      <!-- 总览 -->
      <el-tab-pane label="总览" name="overview">
        <div v-loading="loadingOverview">
          <el-row :gutter="12">
            <el-col :span="6" v-for="c in statCards" :key="c.label">
              <div class="stat-card">
                <div class="stat-value">{{ c.value }}</div>
                <div class="stat-label">{{ c.label }}</div>
                <div class="stat-sub">{{ c.sub }}</div>
              </div>
            </el-col>
          </el-row>

          <div class="block">
            <div class="block-head">
              <span class="block-title">最近提问</span>
              <el-button size="small" @click="loadOverview">刷新</el-button>
            </div>
            <el-table :data="recentQa" size="small" border>
              <el-table-column prop="username" label="提问人" width="110" />
              <el-table-column prop="question" label="问题" show-overflow-tooltip />
              <el-table-column label="评价" width="100">
                <template #default="{ row }">
                  <el-tag v-if="row.rating === 1" size="small" type="success">有用</el-tag>
                  <el-tag v-else-if="row.rating === -1" size="small" type="danger">没用</el-tag>
                  <el-tag v-else-if="row.handoff === 1" size="small" type="warning">转人工</el-tag>
                  <span v-else class="muted">—</span>
                </template>
              </el-table-column>
              <el-table-column label="时间" width="170">
                <template #default="{ row }">{{ fmt(row.createdAt) }}</template>
              </el-table-column>
              <el-table-column label="操作" width="90">
                <template #default="{ row }">
                  <el-button link type="primary" @click="showQa(row)">查看</el-button>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </div>
      </el-tab-pane>

      <!-- 用户管理 -->
      <el-tab-pane label="用户管理" name="users">
        <div class="toolbar">
          <el-input v-model="userKeyword" placeholder="搜索用户名" clearable style="width: 200px" @keyup.enter="loadUsers" />
          <el-select v-model="userRole" placeholder="全部角色" clearable style="width: 130px" @change="loadUsers">
            <el-option label="学生" value="student" />
            <el-option label="教师" value="teacher" />
            <el-option label="管理员" value="admin" />
          </el-select>
          <el-button @click="loadUsers">查询</el-button>
          <el-button type="primary" @click="openCreate">新建账号</el-button>
          <span class="muted">共 {{ users.length }} 个账号；停用后不能登录，历史数据保留。</span>
        </div>
        <el-table :data="users" border v-loading="loadingUsers">
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="username" label="用户名" width="150" />
          <el-table-column label="角色" width="140">
            <template #default="{ row }">
              <el-select :model-value="row.role" size="small" @change="(v) => changeRole(row, v)">
                <el-option label="学生" value="student" />
                <el-option label="教师" value="teacher" />
                <el-option label="管理员" value="admin" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="110">
            <template #default="{ row }">
              <el-switch :model-value="row.enabled === 1" @change="(v) => toggleStatus(row, v)" />
              <span class="muted">{{ row.enabled === 1 ? '启用' : '停用' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="注册时间" width="180">
            <template #default="{ row }">{{ fmt(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="180">
            <template #default="{ row }">
              <el-button link type="primary" @click="openReset(row)">重置密码</el-button>
              <el-button link type="danger" @click="removeUser(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- 资料管理 -->
      <el-tab-pane label="资料管理" name="docs">
        <div class="toolbar">
          <el-select v-model="docStatus" placeholder="全部状态" clearable style="width: 140px" @change="loadDocs">
            <el-option label="待审核" value="pending" />
            <el-option label="已通过" value="approved" />
            <el-option label="已驳回" value="rejected" />
          </el-select>
          <el-button @click="loadDocs">刷新</el-button>
          <el-upload :auto-upload="true" :http-request="onUpload" action="#" :show-file-list="false">
            <el-button type="primary">上传资料</el-button>
          </el-upload>
          <span class="muted">通过后才会被检索引用；删除会同时删除该资料的切片。</span>
        </div>
        <el-table :data="docs" border v-loading="loadingDocs">
          <el-table-column prop="title" label="标题" show-overflow-tooltip />
          <el-table-column prop="fileName" label="文件名" show-overflow-tooltip />
          <el-table-column prop="uploadUser" label="上传人" width="110" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="tagType(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="上传时间" width="170">
            <template #default="{ row }">{{ fmt(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="250">
            <template #default="{ row }">
              <el-button link type="primary" @click="openChunks(row)">切片</el-button>
              <el-button v-if="row.status !== 'approved'" link type="success" @click="review(row, 'approved')">通过</el-button>
              <el-button v-if="row.status !== 'rejected'" link type="warning" @click="review(row, 'rejected')">驳回</el-button>
              <el-button link type="danger" @click="removeDoc(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- 问答审计 -->
      <el-tab-pane label="问答审计" name="qa">
        <div class="toolbar">
          <el-input v-model="qaKeyword" placeholder="按问题或回答关键词搜索" clearable style="width: 280px" @keyup.enter="loadQa" />
          <el-button type="primary" @click="loadQa">搜索</el-button>
          <span class="muted">用于查错、查未命中、复核差评；只读，不改学生数据。</span>
        </div>
        <el-table :data="qaList" border v-loading="loadingQa">
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="username" label="提问人" width="110" />
          <el-table-column prop="question" label="问题" show-overflow-tooltip />
          <el-table-column label="回答" show-overflow-tooltip>
            <template #default="{ row }">{{ shorten(row.answer, 60) }}</template>
          </el-table-column>
          <el-table-column label="标记" width="100">
            <template #default="{ row }">
              <el-tag v-if="row.rating === 1" size="small" type="success">有用</el-tag>
              <el-tag v-else-if="row.rating === -1" size="small" type="danger">没用</el-tag>
              <el-tag v-else-if="row.handoff === 1" size="small" type="warning">转人工</el-tag>
              <span v-else class="muted">—</span>
            </template>
          </el-table-column>
          <el-table-column label="时间" width="170">
            <template #default="{ row }">{{ fmt(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="90">
            <template #default="{ row }">
              <el-button link type="primary" @click="showQa(row)">查看</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- 系统信息 -->
      <el-tab-pane label="系统信息" name="system">
        <el-descriptions :column="2" border v-loading="loadingOverview">
          <el-descriptions-item label="运行模式">{{ overview.llm ? overview.llm.mode : '-' }}</el-descriptions-item>
          <el-descriptions-item label="模型">{{ overview.llm ? overview.llm.model : '-' }}</el-descriptions-item>
          <el-descriptions-item label="远程 Key">
            <el-tag size="small" :type="overview.llm && overview.llm.keyConfigured ? 'success' : 'info'">
              {{ overview.llm && overview.llm.keyConfigured ? '已通过环境变量注入' : '未配置（走本地兜底）' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="检索 topK">{{ overview.topK }}</el-descriptions-item>
          <el-descriptions-item label="切片长度">{{ overview.chunkSize }} 字</el-descriptions-item>
          <el-descriptions-item label="数据库">H2 文件库 data/ragdb（重启保留）</el-descriptions-item>
          <el-descriptions-item label="后端 / 前端端口">8080 / 5173</el-descriptions-item>
          <el-descriptions-item label="账号规模">
            学生 {{ overview.studentCount || 0 }} · 教师 {{ overview.teacherCount || 0 }} · 管理员 {{ overview.adminCount || 0 }}
          </el-descriptions-item>
        </el-descriptions>
        <el-alert
          class="sys-note"
          type="info"
          :closable="false"
          title="远程大模型说明"
          description="默认关闭远程调用，既不用花钱也不受额度影响；如需开启，在 application.yml 把 llm.enabled 改为 true，并通过环境变量 LLM_API_KEY 注入密钥（密钥不要写进仓库）。免费额度用尽后请改回 false，随时回到本地兜底。"
        />
        <div class="sys-actions">
          <el-button @click="exportLog">导出近 7 天提问日志（CSV）</el-button>
          <el-button @click="downloadReport">下载近 7 天答疑周报（MD）</el-button>
        </div>
      </el-tab-pane>
    </el-tabs>

    <!-- 新建账号 -->
    <el-dialog v-model="createDialog" title="新建账号" width="420px">
      <el-form label-width="80px">
        <el-form-item label="用户名">
          <el-input v-model="createForm.username" placeholder="3-20 个字符" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="createForm.password" placeholder="6-20 个字符" show-password />
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="createForm.role" style="width: 100%">
            <el-option label="学生" value="student" />
            <el-option label="教师" value="teacher" />
            <el-option label="管理员" value="admin" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="createUser">创建</el-button>
      </template>
    </el-dialog>

    <!-- 重置密码 -->
    <el-dialog v-model="resetDialog" :title="`重置密码：${resetTarget.username || ''}`" width="420px">
      <el-input v-model="resetPassword" placeholder="新密码（6-20 个字符）" show-password />
      <template #footer>
        <el-button @click="resetDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="doReset">确认重置</el-button>
      </template>
    </el-dialog>

    <!-- 问答详情 -->
    <el-dialog v-model="qaDialog" title="问答详情" width="680px">
      <div class="qa-block"><b>学生提问：</b>{{ qaDetail.question }}</div>
      <div class="qa-block"><b>回答：</b><span class="pre">{{ qaDetail.answer }}</span></div>
      <div class="qa-block" v-if="qaDetail.sources"><b>来源：</b>{{ qaDetail.sources }}</div>
      <div class="qa-block" v-if="qaDetail.feedback"><b>学生反馈：</b>{{ qaDetail.feedback }}</div>
    </el-dialog>

    <!-- 切片 -->
    <el-dialog v-model="chunkDialog" :title="`切片：${chunkTitle}`" width="640px">
      <el-timeline>
        <el-timeline-item v-for="c in chunks" :key="c.id">
          <div class="chunk-index">切片 #{{ c.chunkIndex + 1 }}<span v-if="c.section" class="muted"> · {{ c.section }}</span></div>
          <div class="chunk-content">{{ c.content }}</div>
        </el-timeline-item>
      </el-timeline>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api.js'

const pane = ref('overview')
const overview = ref({})
const loadingOverview = ref(false)
const recentQa = ref([])

const users = ref([])
const loadingUsers = ref(false)
const userKeyword = ref('')
const userRole = ref('')

const docs = ref([])
const loadingDocs = ref(false)
const docStatus = ref('')

const qaList = ref([])
const loadingQa = ref(false)
const qaKeyword = ref('')

const saving = ref(false)
const createDialog = ref(false)
const createForm = ref({ username: '', password: '123456', role: 'student' })
const resetDialog = ref(false)
const resetTarget = ref({})
const resetPassword = ref('')

const qaDialog = ref(false)
const qaDetail = ref({})
const chunkDialog = ref(false)
const chunkTitle = ref('')
const chunks = ref([])

const statCards = computed(() => {
  const o = overview.value
  return [
    { label: '账号总数', value: o.userCount || 0, sub: `学生 ${o.studentCount || 0} · 教师 ${o.teacherCount || 0}` },
    { label: '资料 / 切片', value: `${o.docCount || 0} / ${o.chunkCount || 0}`, sub: `待审核 ${o.pendingCount || 0}` },
    { label: '今日提问', value: o.qaToday || 0, sub: `近 7 天 ${o.qaWeek || 0}` },
    { label: '累计提问', value: o.qaAll || 0, sub: '全部问答记录' },
    { label: '转人工率', value: o.handoffRate == null ? '-' : o.handoffRate + '%', sub: `转人工 ${o.handoffCount || 0} 条` },
    { label: '学生满意度', value: o.satisfaction == null ? '-' : o.satisfaction + '%', sub: `好评 ${o.goodCount || 0} · 差评 ${o.badCount || 0}` },
    { label: '答疑准确率', value: o.accuracy == null ? '-' : o.accuracy + '%', sub: `已抽检 ${o.reviewedCount || 0} 条` },
    { label: '待审核资料', value: o.pendingCount || 0, sub: `已通过 ${o.approvedCount || 0}` }
  ]
})

async function loadOverview() {
  loadingOverview.value = true
  try {
    overview.value = await api.adminOverview()
    recentQa.value = await api.adminQa('', 10)
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loadingOverview.value = false
  }
}

async function loadUsers() {
  loadingUsers.value = true
  try {
    users.value = await api.adminUsers(userKeyword.value, userRole.value)
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loadingUsers.value = false
  }
}

async function loadDocs() {
  loadingDocs.value = true
  try {
    docs.value = await api.adminDocs(docStatus.value)
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loadingDocs.value = false
  }
}

async function loadQa() {
  loadingQa.value = true
  try {
    qaList.value = await api.adminQa(qaKeyword.value, 50)
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loadingQa.value = false
  }
}

function openCreate() {
  createForm.value = { username: '', password: '123456', role: 'student' }
  createDialog.value = true
}

async function createUser() {
  saving.value = true
  try {
    await api.adminCreateUser(createForm.value)
    ElMessage.success('账号已创建')
    createDialog.value = false
    loadUsers()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    saving.value = false
  }
}

function openReset(row) {
  resetTarget.value = row
  resetPassword.value = ''
  resetDialog.value = true
}

async function doReset() {
  saving.value = true
  try {
    await api.adminResetPassword(resetTarget.value.id, resetPassword.value)
    ElMessage.success('密码已重置')
    resetDialog.value = false
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    saving.value = false
  }
}

async function changeRole(row, role) {
  try {
    await api.updateUserRole(row.id, role)
    ElMessage.success('角色已更新')
    loadUsers()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function toggleStatus(row, enabled) {
  try {
    await api.adminSetUserStatus(row.id, enabled)
    ElMessage.success(enabled ? '账号已启用' : '账号已停用')
    loadUsers()
  } catch (e) {
    ElMessage.error(e.message)
    loadUsers()
  }
}

async function removeUser(row) {
  try {
    await ElMessageBox.confirm(`确定删除账号「${row.username}」？该账号将无法登录。`, '删除确认', { type: 'warning' })
    await api.adminDeleteUser(row.id)
    ElMessage.success('已删除')
    loadUsers()
  } catch (e) {
    if (e !== 'cancel') ElMessage.error(e.message || '操作已取消')
  }
}

async function review(row, status) {
  try {
    await api.reviewDoc(row.id, status)
    ElMessage.success(status === 'approved' ? '已通过，可被检索引用' : '已驳回')
    loadDocs()
    loadOverview()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function removeDoc(row) {
  try {
    await ElMessageBox.confirm(`确定删除资料「${row.title}」及其全部切片？`, '删除确认', { type: 'warning' })
    await api.adminDeleteDoc(row.id)
    ElMessage.success('已删除')
    loadDocs()
    loadOverview()
  } catch (e) {
    if (e !== 'cancel') ElMessage.error(e.message || '操作已取消')
  }
}

async function onUpload(opt) {
  const fd = new FormData()
  fd.append('file', opt.file)
  fd.append('title', opt.file.name)
  try {
    await api.uploadDoc(fd)
    ElMessage.success('上传成功，可在列表里直接通过')
    loadDocs()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function openChunks(row) {
  chunkTitle.value = row.title
  chunks.value = await api.listChunks(row.id)
  chunkDialog.value = true
}

function showQa(row) {
  qaDetail.value = row
  qaDialog.value = true
}

async function exportLog() {
  try {
    const blob = await api.exportQuestionLog(7)
    saveBlob(blob, `提问日志-近7天-${today()}.csv`)
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function downloadReport() {
  try {
    const blob = await api.downloadWeeklyReport(7)
    saveBlob(blob, `答疑周报-${today()}.md`)
  } catch (e) {
    ElMessage.error(e.message)
  }
}

function saveBlob(blob, name) {
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = name
  a.click()
  URL.revokeObjectURL(url)
}

function today() {
  return new Date().toISOString().substring(0, 10)
}

function fmt(t) {
  if (!t) return '-'
  return String(t).replace('T', ' ').substring(0, 19)
}

function shorten(text, n) {
  if (!text) return ''
  return text.length > n ? text.substring(0, n) + '…' : text
}

function statusText(s) {
  return { pending: '待审核', approved: '已通过', rejected: '已驳回', ready: '已通过' }[s] || s
}

function tagType(s) {
  return { pending: 'warning', approved: 'success', rejected: 'danger', ready: 'success' }[s] || 'info'
}

onMounted(() => {
  loadOverview()
  loadUsers()
  loadDocs()
  loadQa()
})
</script>

<style scoped>
.stat-card {
  border: 1px solid #ebeef5;
  border-radius: 8px;
  padding: 12px 14px;
  margin-bottom: 12px;
  background: #fafcff;
}
.stat-value {
  font-size: 24px;
  font-weight: 600;
  color: #1f6feb;
}
.stat-label {
  font-size: 13px;
  color: #303133;
  margin-top: 2px;
}
.stat-sub {
  font-size: 12px;
  color: #909399;
  margin-top: 2px;
}
.block {
  margin-top: 8px;
}
.block-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}
.block-title {
  font-weight: 600;
}
.toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
  flex-wrap: wrap;
}
.muted {
  font-size: 12px;
  color: #909399;
}
.qa-block {
  margin-bottom: 10px;
  line-height: 1.7;
}
.pre {
  white-space: pre-wrap;
}
.chunk-index {
  font-weight: 600;
  margin-bottom: 4px;
}
.chunk-content {
  color: #606266;
  line-height: 1.6;
}
.sys-note {
  margin-top: 14px;
}
.sys-actions {
  margin-top: 14px;
  display: flex;
  gap: 10px;
}
</style>