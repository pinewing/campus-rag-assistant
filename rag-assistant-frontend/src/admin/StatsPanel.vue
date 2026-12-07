<template>
  <el-card>
    <template #header>问答统计</template>
    <el-row :gutter="16">
      <el-col :span="4" v-for="card in cards" :key="card.label">
        <el-statistic :title="card.label" :value="card.value" class="stat" />
      </el-col>
    </el-row>

    <el-divider />

    <h4>最近问答记录</h4>
    <el-table :data="qa" border v-loading="loading" style="margin-top: 12px">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="question" label="问题" />
      <el-table-column prop="answer" label="回答摘要" show-overflow-tooltip />
      <el-table-column label="时间" width="180">
        <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
      </el-table-column>
    </el-table>
  </el-card>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api.js'

const stats = ref({})
const qa = ref([])
const loading = ref(false)

const cards = computed(() => [
  { label: '用户总数', value: stats.value.userCount || 0 },
  { label: '资料总数', value: stats.value.docCount || 0 },
  { label: '待审核', value: stats.value.pendingCount || 0 },
  { label: '已通过', value: stats.value.approvedCount || 0 },
  { label: '已驳回', value: stats.value.rejectedCount || 0 },
  { label: '切片总数', value: stats.value.chunkCount || 0 },
  { label: '问答总数', value: stats.value.qaCount || 0 }
])

async function load() {
  loading.value = true
  try {
    stats.value = await api.adminStats()
    qa.value = await api.adminQa(10)
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

function formatTime(t) {
  if (!t) return '-'
  return String(t).replace('T', ' ').substring(0, 19)
}

onMounted(load)
</script>

<style scoped>
.stat {
  margin-bottom: 16px;
}
h4 {
  margin: 0 0 4px;
}
</style>
