<template>
  <el-card>
    <template #header>资料审核</template>
    <div class="filter">
      <span>状态：</span>
      <el-select v-model="status" size="small" style="width: 160px" @change="load">
        <el-option label="全部" value="" />
        <el-option label="待审核" value="pending" />
        <el-option label="已通过" value="approved" />
        <el-option label="已驳回" value="rejected" />
      </el-select>
    </div>
    <el-table :data="docs" border v-loading="loading" style="margin-top: 12px">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="title" label="标题" />
      <el-table-column prop="fileName" label="文件名" />
      <el-table-column prop="uploadUser" label="上传人" width="120" />
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <el-tag :type="tagType(row.status)">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="180">
        <template #default="{ row }">
          <template v-if="row.status === 'pending'">
            <el-button link type="success" @click="review(row, 'approved')">通过</el-button>
            <el-button link type="danger" @click="review(row, 'rejected')">驳回</el-button>
          </template>
          <span v-else class="muted">—</span>
        </template>
      </el-table-column>
    </el-table>
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api.js'

const docs = ref([])
const loading = ref(false)
const status = ref('')

async function load() {
  loading.value = true
  try {
    docs.value = await api.adminDocs(status.value || null)
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

async function review(row, s) {
  try {
    await api.reviewDoc(row.id, s)
    ElMessage.success(s === 'approved' ? '已通过' : '已驳回')
    load()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

function statusText(s) {
  return { pending: '待审核', approved: '已通过', rejected: '已驳回' }[s] || s
}

function tagType(s) {
  return { pending: 'warning', approved: 'success', rejected: 'danger' }[s] || 'info'
}

onMounted(load)
</script>

<style scoped>
.filter {
  display: flex;
  align-items: center;
  gap: 8px;
}
.muted {
  color: #c0c4cc;
}
</style>
