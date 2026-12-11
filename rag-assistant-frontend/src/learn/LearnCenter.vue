<template>
  <div class="learn">
    <el-tabs v-model="tab">
      <!-- 知识点拆解 -->
      <el-tab-pane label="知识点拆解" name="explain">
        <el-alert type="info" :closable="false" show-icon
          title="按“定义 → 要点 → 易错 → 练习”四步讲解，同一问题可以反复问，不会不耐烦。" />
        <div class="row">
          <el-input v-model="topic" placeholder="输入知识点或问题，例如：死锁、TCP 三次握手、过拟合"
            @keydown.enter="doExplain" />
          <el-button type="primary" :loading="explaining" @click="doExplain">拆解</el-button>
        </div>
        <div class="quick">
          <el-tag v-for="k in quickTopics" :key="k" class="quick-tag" @click="explainQuick(k)">{{ k }}</el-tag>
        </div>

        <el-card v-if="explainResult" class="mt" shadow="never">
          <template #header>
            <b>{{ explainResult.question }}</b>
            <span class="hint">（{{ explainResult.matched ? '已命中课程资料' : '资料未覆盖' }}）</span>
          </template>
          <div v-for="(s, i) in explainResult.steps" :key="i" class="step">
            <div class="step-title">{{ s.title }}</div>
            <ul class="step-list">
              <li v-for="(it, j) in s.items" :key="j">{{ it }}</li>
            </ul>
          </div>
          <div v-if="explainResult.sources.length" class="sources">
            参考来源：
            <el-tag v-for="(s, i) in explainResult.sources" :key="i" size="small" class="mt4">
              《{{ s.title }}》片段 #{{ s.chunkIndex + 1 }}
            </el-tag>
          </div>
        </el-card>
      </el-tab-pane>

      <!-- 练习与批改 -->
      <el-tab-pane label="练习与批改" name="practice">
        <el-alert type="warning" :closable="false" show-icon
          title="客观题自动判分；简答题按参考答案关键词命中率初评，标注“需教师复核”。" />
        <div class="row">
          <el-select v-model="practiceSubject" placeholder="选择学科" clearable style="width: 200px">
            <el-option v-for="s in subjects" :key="s" :label="s" :value="s" />
          </el-select>
          <el-input v-model="practiceKnowledge" placeholder="知识点（可留空）" style="width: 220px" />
          <el-input-number v-model="practiceCount" :min="1" :max="10" />
          <el-button type="primary" :loading="picking" @click="pickQuestions">抽题</el-button>
        </div>

        <div v-if="practiceList.length" class="mt">
          <el-card v-for="(q, idx) in practiceList" :key="q.id" class="q-card" shadow="never">
            <div class="q-stem">
              <el-tag size="small" :type="typeTag(q.type)">{{ typeText(q.type) }}</el-tag>
              <span class="q-idx">{{ idx + 1 }}.</span>{{ q.stem }}
              <span class="hint">（{{ q.knowledge }} · {{ q.difficulty }}）</span>
            </div>

            <el-radio-group v-if="q.type === 'single'" v-model="answers[q.id]" class="opts">
              <el-radio v-for="(o, oi) in splitOptions(q.options)" :key="oi" :label="letter(oi)" class="opt">
                {{ o }}
              </el-radio>
            </el-radio-group>

            <el-radio-group v-else-if="q.type === 'judge'" v-model="answers[q.id]" class="opts">
              <el-radio label="正确">正确</el-radio>
              <el-radio label="错误">错误</el-radio>
            </el-radio-group>

            <el-input v-else v-model="answers[q.id]" type="textarea" :rows="3" placeholder="写下你的答案" />
          </el-card>

          <el-button type="primary" :loading="submitting" @click="submitPractice">提交并批改</el-button>
          <el-button @click="practiceList = []; result = null">清空</el-button>
        </div>

        <el-card v-if="result" class="mt" shadow="never">
          <template #header>
            <b>批改结果：{{ result.score }} 分</b>
            <span v-if="result.needManual" class="hint">（{{ result.needManual }} 道简答题需教师复核）</span>
          </template>
          <el-table :data="result.detail" border size="small">
            <el-table-column prop="stem" label="题目" min-width="220" show-overflow-tooltip />
            <el-table-column prop="yourAnswer" label="你的答案" width="140" show-overflow-tooltip />
            <el-table-column prop="correctAnswer" label="参考答案" width="140" show-overflow-tooltip />
            <el-table-column label="结果" width="110">
              <template #default="{ row }">
                <el-tag :type="row.correct ? 'success' : 'danger'" size="small">
                  {{ row.correct ? '正确' : '错误' }}
                </el-tag>
                <el-tag v-if="row.needManual" type="warning" size="small" class="ml4">待复核</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="score" label="得分" width="70" />
          </el-table>
          <div class="tip">{{ result.tip }}</div>
        </el-card>
      </el-tab-pane>

      <!-- 错题本 -->
      <el-tab-pane label="错题本" name="wrong">
        <div class="row">
          <el-button :loading="loadingWrong" @click="loadWrong">刷新错题本</el-button>
          <span class="hint">共 {{ wrong.count }} 道错题</span>
        </div>
        <el-table :data="wrong.items" border size="small" class="mt">
          <el-table-column prop="stem" label="题目" min-width="240" show-overflow-tooltip />
          <el-table-column prop="knowledge" label="知识点" width="130" />
          <el-table-column prop="yourAnswer" label="我的作答" width="140" show-overflow-tooltip />
          <el-table-column prop="correctAnswer" label="正确答案" width="120" show-overflow-tooltip />
          <el-table-column prop="analysis" label="解析" min-width="220" show-overflow-tooltip />
        </el-table>
        <div v-if="Object.keys(wrong.byKnowledge || {}).length" class="mt">
          <div class="step-title">按知识点统计</div>
          <el-tag v-for="(v, k) in wrong.byKnowledge" :key="k" class="mt4" type="danger" effect="plain">
            {{ k }} × {{ v }}
          </el-tag>
        </div>
      </el-tab-pane>

      <!-- 学习报告 -->
      <el-tab-pane label="学习报告" name="report">
        <div class="row">
          <el-button :loading="loadingReport" @click="loadReport">生成学习体检报告</el-button>
        </div>
        <div v-if="report" class="stats mt">
          <el-card shadow="never"><div class="num">{{ report.qaCount }}</div><div class="lbl">提问次数</div></el-card>
          <el-card shadow="never"><div class="num">{{ report.submissionCount }}</div><div class="lbl">练习次数</div></el-card>
          <el-card shadow="never"><div class="num">{{ report.questionCount }}</div><div class="lbl">作答题目</div></el-card>
          <el-card shadow="never"><div class="num">{{ report.accuracy }}%</div><div class="lbl">正确率</div></el-card>
          <el-card shadow="never"><div class="num">{{ report.avgScore }}</div><div class="lbl">平均分</div></el-card>
        </div>

        <el-table v-if="report && report.subjects.length" :data="report.subjects" border size="small" class="mt">
          <el-table-column prop="subject" label="学科" />
          <el-table-column prop="total" label="题量" width="90" />
          <el-table-column prop="correct" label="答对" width="90" />
          <el-table-column prop="accuracy" label="正确率(%)" width="110" />
        </el-table>

        <el-table v-if="report && report.weakPoints.length" :data="report.weakPoints" border size="small" class="mt">
          <el-table-column prop="knowledge" label="薄弱知识点" />
          <el-table-column prop="total" label="涉及题量" width="110" />
          <el-table-column prop="accuracy" label="正确率(%)" width="110" />
        </el-table>

        <el-card v-if="report" class="mt" shadow="never">
          <div class="step-title">学习建议</div>
          <ul class="step-list">
            <li v-for="(s, i) in report.suggestions" :key="i">{{ s }}</li>
          </ul>
        </el-card>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api.js'

const tab = ref('explain')
const quickTopics = ['死锁', 'TCP 三次握手', '进程与线程的区别', '数据库事务 ACID', '过拟合', '快速排序']

// 知识点拆解
const topic = ref('')
const explaining = ref(false)
const explainResult = ref(null)

// 练习
const subjects = ['操作系统', '计算机网络', '数据结构与算法', '数据库基础', '计算机组成原理',
  '软件工程', '程序设计语言基础', '机器学习入门']
const practiceSubject = ref('操作系统')
const practiceKnowledge = ref('')
const practiceCount = ref(5)
const picking = ref(false)
const practiceList = ref([])
const answers = ref({})
const submitting = ref(false)
const result = ref(null)

// 错题本 / 报告
const wrong = ref({ count: 0, items: [], byKnowledge: {} })
const loadingWrong = ref(false)
const report = ref(null)
const loadingReport = ref(false)

onMounted(() => {
  explainQuick('死锁')
})

async function doExplain() {
  const t = topic.value.trim()
  if (!t) {
    ElMessage.warning('请先输入知识点')
    return
  }
  explaining.value = true
  try {
    explainResult.value = await api.explain(t)
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    explaining.value = false
  }
}

function explainQuick(k) {
  topic.value = k
  doExplain()
}

async function pickQuestions() {
  picking.value = true
  try {
    practiceList.value = await api.recommend({
      subject: practiceSubject.value,
      knowledge: practiceKnowledge.value.trim(),
      count: practiceCount.value
    })
    answers.value = {}
    result.value = null
    if (!practiceList.value.length) {
      ElMessage.warning('该知识点暂无题目，可换个学科试试')
    }
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    picking.value = false
  }
}

async function submitPractice() {
  if (!practiceList.value.length) return
  submitting.value = true
  try {
    result.value = await api.submitPaper({
      paperId: 0,
      questionIds: practiceList.value.map(q => q.id),
      answers: answers.value
    })
    ElMessage.success('批改完成')
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

async function loadWrong() {
  loadingWrong.value = true
  try {
    wrong.value = await api.wrongBook()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loadingWrong.value = false
  }
}

async function loadReport() {
  loadingReport.value = true
  try {
    report.value = await api.learnReport()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loadingReport.value = false
  }
}

function splitOptions(options) {
  return options ? options.split('||').map(o => o.trim()).filter(Boolean) : []
}

function letter(i) {
  return 'ABCDEFG'[i]
}

function typeText(t) {
  return { single: '单选', judge: '判断', short: '简答' }[t] || t
}

function typeTag(t) {
  return { single: '', judge: 'success', short: 'warning' }[t] || 'info'
}
</script>

<style scoped>
.learn {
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
.quick {
  margin-bottom: 8px;
}
.quick-tag {
  margin-right: 8px;
  cursor: pointer;
}
.mt {
  margin-top: 16px;
}
.mt4 {
  margin: 4px 8px 0 0;
}
.ml4 {
  margin-left: 4px;
}
.hint {
  color: #909399;
  font-size: 12px;
  margin-left: 6px;
}
.step {
  margin-bottom: 14px;
}
.step-title {
  font-weight: 600;
  color: #303133;
  margin-bottom: 6px;
}
.step-list {
  margin: 0;
  padding-left: 20px;
  line-height: 1.8;
  color: #606266;
}
.sources {
  font-size: 12px;
  color: #909399;
  border-top: 1px dashed #ebeef5;
  padding-top: 10px;
}
.q-card {
  margin-bottom: 12px;
}
.q-stem {
  font-weight: 500;
  margin-bottom: 8px;
  line-height: 1.7;
}
.q-idx {
  margin: 0 4px;
}
.opts {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.opt {
  margin-right: 0;
}
.tip {
  margin-top: 10px;
  font-size: 12px;
  color: #e6a23c;
}
.stats {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 12px;
}
.stats .num {
  font-size: 22px;
  font-weight: 600;
  color: #409eff;
}
.stats .lbl {
  font-size: 12px;
  color: #909399;
}
</style>