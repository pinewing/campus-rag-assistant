<template>
  <div class="campus">
    <el-tabs v-model="tab">
      <el-tab-pane label="校园问答" name="faq">
        <div class="row">
          <el-input v-model="keyword" placeholder="问点什么，例如：奖学金怎么申请、报销要哪些材料、校园网连不上"
            @keydown.enter="searchFaq" />
          <el-button type="primary" :loading="searching" @click="searchFaq">查询</el-button>
        </div>
        <div class="cats">
          <el-tag :effect="category === '' ? 'dark' : 'plain'" class="cat" @click="pickCategory('')">全部</el-tag>
          <el-tag v-for="c in categories" :key="c" :effect="category === c ? 'dark' : 'plain'" class="cat"
            @click="pickCategory(c)">{{ c }}</el-tag>
        </div>

        <el-empty v-if="!faqList.length" description="没有匹配的问答，可以换个说法，或提交工单让值班老师处理" />
        <el-collapse v-else v-model="opened">
          <el-collapse-item v-for="f in faqList" :key="f.id" :name="f.id">
            <template #title>
              <el-tag size="small" type="info" class="mr6">{{ f.category }}</el-tag>{{ f.question }}
            </template>
            <div class="answer">{{ f.answer }}</div>
          </el-collapse-item>
        </el-collapse>
        <div class="note">以上为校内常见问题知识库的检索结果，具体办理以学校最新通知为准。</div>
      </el-tab-pane>

      <el-tab-pane label="办事工单" name="ticket">
        <el-card shadow="never">
          <template #header><b>提交工单</b></template>
          <el-form label-width="80px">
            <el-form-item label="标题">
              <el-input v-model="ticket.title" placeholder="一句话说明问题" style="width: 420px" />
            </el-form-item>
            <el-form-item label="分类">
              <el-select v-model="ticket.category" style="width: 200px">
                <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
              </el-select>
            </el-form-item>
            <el-form-item label="详情">
              <el-input v-model="ticket.content" type="textarea" :rows="3" placeholder="补充时间、地点、已尝试的处理方式" />
            </el-form-item>
            <el-button type="primary" :loading="creating" @click="submitTicket">提交工单</el-button>
          </el-form>
        </el-card>

        <el-card class="mt" shadow="never">
          <template #header>
            <b>{{ isAdmin ? '全部工单' : '我的工单' }}</b>
            <el-button link type="primary" class="ml8" @click="loadTickets">刷新</el-button>
          </template>
          <el-table :data="tickets" border size="small">
            <el-table-column prop="id" label="ID" width="60" />
            <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
            <el-table-column prop="category" label="分类" width="120" />
            <el-table-column label="状态" width="110">
              <template #default="{ row }">
                <el-tag size="small" :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="reply" label="处理回复" min-width="200" show-overflow-tooltip />
            <el-table-column v-if="isAdmin" label="处理" width="150">
              <template #default="{ row }">
                <el-button link type="primary" @click="openHandle(row)">处理</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>

        <el-dialog v-model="handleDialog" title="处理工单" width="520px">
          <el-form label-width="70px">
            <el-form-item label="状态">
              <el-select v-model="handleForm.status" style="width: 180px">
                <el-option label="已受理" value="processing" />
                <el-option label="已完成" value="done" />
                <el-option label="已关闭" value="closed" />
              </el-select>
            </el-form-item>
            <el-form-item label="回复">
              <el-input v-model="handleForm.reply" type="textarea" :rows="4" placeholder="告知办理进度或结果" />
            </el-form-item>
          </el-form>
          <template #footer>
            <el-button @click="handleDialog = false">取消</el-button>
            <el-button type="primary" @click="saveHandle">保存</el-button>
          </template>
        </el-dialog>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api.js'

const props = defineProps({ isAdmin: { type: Boolean, default: false } })

const tab = ref('faq')
const categories = ref([])
const keyword = ref('')
const category = ref('')
const searching = ref(false)
const faqList = ref([])
const opened = ref([])

const ticket = ref({ title: '', category: '', content: '' })
const creating = ref(false)
const tickets = ref([])
const handleDialog = ref(false)
const handleForm = ref({ id: null, status: 'processing', reply: '' })

onMounted(async () => {
  await loadCategories()
  await searchFaq()
  await loadTickets()
})

async function loadCategories() {
  try {
    categories.value = await api.campusCategories()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function searchFaq() {
  searching.value = true
  try {
    const res = await api.campusFaq(keyword.value.trim(), category.value)
    faqList.value = res.items
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    searching.value = false
  }
}

function pickCategory(c) {
  category.value = c
  searchFaq()
}

async function submitTicket() {
  if (!ticket.value.title.trim()) {
    ElMessage.warning('请填写标题')
    return
  }
  creating.value = true
  try {
    await api.createTicket(ticket.value)
    ElMessage.success('工单已提交')
    ticket.value = { title: '', category: '', content: '' }
    loadTickets()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    creating.value = false
  }
}

async function loadTickets() {
  try {
    tickets.value = props.isAdmin ? await api.allTickets() : await api.myTickets()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

function openHandle(row) {
  handleForm.value = { id: row.id, status: row.status === 'submitted' ? 'processing' : row.status, reply: row.reply || '' }
  handleDialog.value = true
}

async function saveHandle() {
  try {
    await api.updateTicket(handleForm.value.id, {
      status: handleForm.value.status,
      reply: handleForm.value.reply
    })
    ElMessage.success('已更新')
    handleDialog.value = false
    loadTickets()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

function statusText(s) {
  return { submitted: '待受理', processing: '处理中', done: '已完成', closed: '已关闭' }[s] || s
}

function statusType(s) {
  return { submitted: 'warning', processing: '', done: 'success', closed: 'info' }[s] || 'info'
}
</script>

<style scoped>
.campus {
  background: #fff;
  border-radius: 8px;
  padding: 8px 16px 20px;
}
.row {
  display: flex;
  gap: 10px;
  margin: 10px 0;
}
.cats {
  margin-bottom: 10px;
}
.cat {
  margin: 0 8px 8px 0;
  cursor: pointer;
}
.answer {
  line-height: 1.8;
  color: #606266;
  white-space: pre-wrap;
}
.mt {
  margin-top: 14px;
}
.ml8 {
  margin-left: 8px;
}
.mr6 {
  margin-right: 6px;
}
.note {
  margin-top: 10px;
  font-size: 12px;
  color: #909399;
}
</style>