<template>
  <div class="research">
    <el-tabs v-model="tab">
      <el-tab-pane label="文献检索与引文" name="search">
        <el-alert type="info" :closable="false" show-icon
          title="检索范围为平台内置的示例文献库（10 条），用于演示检索、排序与 GB/T 7714 引文生成，不代表真实数据库收录情况。" />
        <div class="row">
          <el-input v-model="q" placeholder="关键词，例如：检索增强、知识图谱、学习分析" @keydown.enter="search" />
          <el-select v-model="kind" placeholder="文献类型" clearable style="width: 150px">
            <el-option label="期刊" value="journal" />
            <el-option label="会议" value="conference" />
            <el-option label="学位论文" value="thesis" />
            <el-option label="专著" value="book" />
          </el-select>
          <el-button type="primary" :loading="loading" @click="search">检索</el-button>
        </div>

        <el-table v-if="docs.length" :data="docs" border size="small" class="mt">
          <el-table-column prop="title" label="题名" min-width="240" show-overflow-tooltip />
          <el-table-column prop="authors" label="作者" width="140" />
          <el-table-column prop="source" label="出处" width="150" show-overflow-tooltip />
          <el-table-column prop="year" label="年份" width="80" />
          <el-table-column label="类型" width="90">
            <template #default="{ row }">{{ kindText(row.kind) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="120">
            <template #default="{ row }">
              <el-button link type="primary" @click="makeCitation(row)">生成引文</el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-card v-if="citation" class="mt" shadow="never">
          <template #header><b>GB/T 7714 格式引文</b></template>
          <div class="citation">{{ citation }}</div>
          <el-button size="small" class="mt" @click="copy(citation)">复制引文</el-button>
        </el-card>
      </el-tab-pane>

      <el-tab-pane label="参考文献格式检查" name="check">
        <el-alert type="warning" :closable="false" show-icon
          title="按 GB/T 7714-2015 的常见要求做规则检查，结果仅供参考，最终以学校或期刊模板为准。" />
        <el-input v-model="refText" type="textarea" :rows="6" class="mt"
          placeholder="每行一条参考文献，例如：&#10;李明, 王芳. 检索增强生成技术在智能问答系统中的应用综述[J]. 计算机应用研究, 2024." />
        <div class="row">
          <el-button type="primary" :loading="checking" @click="doCheck">检查格式</el-button>
        </div>
        <div v-if="checkResult">
          <el-alert :type="checkResult.issueCount ? 'warning' : 'success'" :closable="false"
            :title="checkResult.issueCount ? `发现 ${checkResult.issueCount} 处可能需要修改的地方` : '未发现明显格式问题'" />
          <el-table v-if="checkResult.issues.length" :data="checkResult.issues" border size="small" class="mt">
            <el-table-column prop="index" label="条目" width="70" />
            <el-table-column prop="type" label="问题" width="170" />
            <el-table-column prop="tip" label="修改建议" min-width="260" />
          </el-table>
          <div class="note">{{ checkResult.note }}</div>
        </div>
      </el-tab-pane>

      <el-tab-pane label="论文语句润色" name="polish">
        <el-alert type="info" :closable="false" show-icon
          title="当前为规则级润色（口语化替换、标点与句式提示），不做语义改写和学术翻译；接入大模型后可进一步优化。" />
        <el-input v-model="polishText" type="textarea" :rows="6" class="mt" placeholder="粘贴需要润色的段落" />
        <div class="row">
          <el-button type="primary" :loading="polishing" @click="doPolish">润色</el-button>
          <el-button v-if="polishResult" @click="copy(polishResult.polished)">复制结果</el-button>
        </div>
        <el-card v-if="polishResult" shadow="never">
          <template #header><b>润色结果</b></template>
          <div class="citation">{{ polishResult.polished }}</div>
          <ul class="list">
            <li v-for="(n, i) in polishResult.notes" :key="i">{{ n }}</li>
          </ul>
        </el-card>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api.js'

const tab = ref('search')
const q = ref('检索增强')
const kind = ref('')
const loading = ref(false)
const docs = ref([])
const citation = ref('')

const refText = ref('')
const checking = ref(false)
const checkResult = ref(null)

const polishText = ref('')
const polishing = ref(false)
const polishResult = ref(null)

async function search() {
  loading.value = true
  try {
    const res = await api.researchSearch(q.value.trim(), kind.value)
    docs.value = res.items
    citation.value = ''
    if (!res.items.length) ElMessage.info('示例文献库中没有匹配条目')
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

async function makeCitation(row) {
  try {
    citation.value = await api.citation({
      authors: row.authors,
      title: row.title,
      year: String(row.year || ''),
      source: row.source,
      kind: row.kind
    })
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function doCheck() {
  if (!refText.value.trim()) {
    ElMessage.warning('请先粘贴参考文献')
    return
  }
  checking.value = true
  try {
    checkResult.value = await api.formatCheck(refText.value)
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    checking.value = false
  }
}

async function doPolish() {
  if (!polishText.value.trim()) {
    ElMessage.warning('请先输入需要润色的文字')
    return
  }
  polishing.value = true
  try {
    polishResult.value = await api.polish(polishText.value)
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    polishing.value = false
  }
}

function kindText(k) {
  return { journal: '期刊', conference: '会议', thesis: '学位论文', book: '专著' }[k] || k
}

async function copy(text) {
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('已复制')
  } catch (e) {
    ElMessage.warning('浏览器未授权剪贴板，请手动选择复制')
  }
}
</script>

<style scoped>
.research {
  background: #fff;
  border-radius: 8px;
  padding: 8px 16px 20px;
}
.row {
  display: flex;
  gap: 10px;
  align-items: center;
  margin: 12px 0;
  flex-wrap: wrap;
}
.mt {
  margin-top: 14px;
}
.citation {
  line-height: 1.9;
  color: #303133;
  white-space: pre-wrap;
}
.list {
  padding-left: 20px;
  font-size: 12px;
  color: #909399;
  line-height: 1.7;
}
.note {
  margin-top: 8px;
  font-size: 12px;
  color: #909399;
}
</style>