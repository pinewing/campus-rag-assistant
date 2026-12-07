<template>
  <el-card>
    <template #header>用户管理</template>
    <el-table :data="users" border v-loading="loading">
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="username" label="用户名" />
      <el-table-column label="角色" width="160">
        <template #default="{ row }">
          <el-select :model-value="row.role" size="small" @change="(v) => changeRole(row, v)">
            <el-option label="学生" value="student" />
            <el-option label="管理员" value="admin" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="注册时间" width="200">
        <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
      </el-table-column>
    </el-table>
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api.js'

const users = ref([])
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    users.value = await api.adminUsers()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

async function changeRole(row, role) {
  try {
    await api.updateUserRole(row.id, role)
    ElMessage.success('角色已更新')
    load()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

function formatTime(t) {
  if (!t) return '-'
  return String(t).replace('T', ' ').substring(0, 19)
}

onMounted(load)
</script>
