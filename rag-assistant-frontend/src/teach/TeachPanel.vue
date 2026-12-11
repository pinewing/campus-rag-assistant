<template>
  <div class="teach">
    <el-tabs v-model="tab" @tab-change="relayout">
      <!-- 备课 -->
      <el-tab-pane label="备课：教案/课件/大纲" name="prepare">
        <el-alert type="info" :closable="false" show-icon
          title="按课程资料与教学模板生成结构化草稿，可直接改后再用；生成内容不会照搬受版权保护的教材原文。" />

        <el-card class="mt" shadow="never">
          <template #header><b>教案生成</b></template>
          <div class="row">
            <el-select v-model="plan.subject" placeholder="学科" style="width: 180px">
              <el-option v-for="s in subjects" :key="s" :label="s" :value="s" />
            </el-select>
            <el-input v-model="plan.topic" placeholder="课题，例如：死锁" style="width: 200px" />
            <span class="hint">课时（分钟）</span>
            <el-input-number v-model="plan.minutes" :min="20" :max="120" :step="5" />
            <el-button type="primary" :loading="loadingPlan" @click="genPlan">生成教案</el-button>
          </div>
          <div v-if="planResult">
            <div class="doc-title">{{ planResult.subject }} · {{ planResult.topic }}（{{ planResult.duration }} 分钟）</div>
            <div class="sec"><b>教学目标</b><ul><li v-for="(g, i) in planResult.goals" :key="i">{{ g }}</li></ul></div>
            <div class="sec"><b>重点</b><ul><li v-for="(g, i) in planResult.keyPoints" :key="i">{{ g }}</li></ul></div>
            <div class="sec"><b>难点</b><ul><li v-for="(g, i) in planResult.difficultPoints" :key="i">{{ g }}</li></ul></div>
            <div class="sec"><b>教学过程</b>
              <div v-for="(p, i) in planResult.process" :key="i" class="stage">
                <span class="stage-name">{{ p.stage }}</span>{{ p.detail }}
              </div>
            </div>
            <div class="sec"><b>板书设计</b><ul><li v-for="(g, i) in planResult.board" :key="i">{{ g }}</li></ul></div>
            <div class="sec"><b>分层作业</b><ul><li v-for="(g, i) in planResult.homework" :key="i">{{ g }}</li></ul></div>
            <div class="note">{{ planResult.note }}</div>
          </div>
        </el-card>

        <el-card class="mt" shadow="never">
          <template #header><b>课件大纲</b></template>
          <div class="row">
            <el-input v-model="cw.topic" placeholder="课件主题，例如：死锁" style="width: 240px" />
            <el-button type="primary" :loading="loadingCw" @click="genCourseware">生成课件</el-button>
            <el-button v-if="courseware" @click="copyText(coursewareText)">复制全部</el-button>
          </div>
          <el-collapse v-if="courseware">
            <el-collapse-item v-for="(s, i) in courseware.slides" :key="i" :title="`第 ${i + 1} 页：${s.title}`">
              <ul class="list"><li v-for="(it, j) in s.bullets" :key="j">{{ it }}</li></ul>
            </el-collapse-item>
          </el-collapse>
        </el-card>

        <el-card class="mt" shadow="never">
          <template #header><b>教学大纲</b></template>
          <div class="row">
            <el-input v-model="syl.course" placeholder="课程名称，例如：操作系统" style="width: 240px" />
            <span class="hint">周数</span>
            <el-input-number v-model="syl.weeks" :min="2" :max="20" />
            <el-button type="primary" :loading="loadingSyl" @click="genSyllabus">生成大纲</el-button>
          </div>
          <template v-if="syllabus">
            <div class="note">考核方式：{{ syllabus.assessment }}</div>
            <el-table :data="syllabus.rows" border size="small" class="mt">
              <el-table-column prop="week" label="周次" width="70" />
              <el-table-column prop="topic" label="主题" width="160" />
              <el-table-column prop="content" label="教学内容" />
              <el-table-column prop="homework" label="作业" width="180" />
            </el-table>
          </template>
        </el-card>
      </el-tab-pane>

      <!-- 组卷与批阅 -->
      <el-tab-pane label="组卷与批阅" name="paper">
        <el-card shadow="never">
          <template #header><b>自动组卷</b></template>
          <div class="row">
            <el-input v-model="paperForm.title" placeholder="试卷名称" style="width: 220px" />
            <el-select v-model="paperForm.subject" placeholder="学科" style="width: 170px">
              <el-option v-for="s in subjects" :key="s" :label="s" :value="s" />
            </el-select>
            <el-select v-model="paperForm.difficulty" style="width: 130px">
              <el-option label="混合难度" value="mixed" />
              <el-option label="简单" value="easy" />
              <el-option label="中等" value="medium" />
              <el-option label="较难" value="hard" />
            </el-select>
            <span class="hint">单选</span><el-input-number v-model="paperForm.singleCount" :min="0" :max="20" />
            <span class="hint">判断</span><el-input-number v-model="paperForm.judgeCount" :min="0" :max="20" />
            <span class="hint">简答</span><el-input-number v-model="paperForm.shortCount" :min="0" :max="10" />
            <el-button type="primary" :loading="creatingPaper" @click="createPaper">生成试卷</el-button>
          </div>
          <div v-if="createdPaper" class="note">
            已生成《{{ createdPaper.title }}》，共 {{ createdPaper.questionCount }} 题，满分 {{ createdPaper.totalScore }} 分。
          </div>
        </el-card>

        <el-card class="mt" shadow="never">
          <template #header>
            <b>我的试卷</b>
            <el-button link type="primary" class="ml8" @click="loadPapers">刷新</el-button>
          </template>
          <el-table :data="papers" border size="small">
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column prop="title" label="试卷" />
            <el-table-column prop="subject" label="学科" width="150" />
            <el-table-column prop="totalScore" label="满分" width="80" />
            <el-table-column label="操作" width="200">
              <template #default="{ row }">
                <el-button link type="primary" @click="openPaper(row)">看题目</el-button>
                <el-button link type="primary" @click="openSubs(row)">看答卷</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>

        <el-dialog v-model="paperDialog" :title="currentPaper.title" width="720px">
          <div v-for="(q, i) in paperQuestions" :key="q.id" class="qitem">
            <div><b>{{ i + 1 }}.</b> [{{ typeText(q.type) }}] {{ q.stem }}</div>
            <div class="hint">参考答案：{{ q.answer }}</div>
          </div>
        </el-dialog>

        <el-dialog v-model="subDialog" :title="`答卷 · ${currentPaper.title}`" width="760px">
          <el-empty v-if="!subs.length" description="还没有学生提交" />
          <el-table v-else :data="subs" border size="small">
            <el-table-column prop="id" label="答卷" width="70" />
            <el-table-column prop="userId" label="学生ID" width="90" />
            <el-table-column prop="score" label="机评分" width="90" />
            <el-table-column prop="needManual" label="待复核" width="90" />
            <el-table-column label="操作" width="120">
              <template #default="{ row }">
                <el-button link type="primary" @click="confirm(row)">确认分数</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-dialog>
      </el-tab-pane>

      <!-- 题库 -->
      <el-tab-pane label="题库" name="bank">
        <div class="row">
          <el-select v-model="bankSubject" placeholder="按学科筛选" clearable style="width: 200px" @change="loadQuestions">
            <el-option v-for="s in subjects" :key="s" :label="s" :value="s" />
          </el-select>
          <el-button @click="loadQuestions">刷新</el-button>
          <span class="hint">共 {{ questions.length }} 题</span>
        </div>
        <el-table ref="bankTable" :data="questions" border size="small" max-height="360">
          <el-table-column prop="id" label="ID" width="60" />
          <el-table-column prop="stem" label="题干" min-width="260" show-overflow-tooltip />
          <el-table-column label="题型" width="80">
            <template #default="{ row }">{{ typeText(row.type) }}</template>
          </el-table-column>
          <el-table-column prop="knowledge" label="知识点" width="120" />
          <el-table-column prop="difficulty" label="难度" width="90" />
          <el-table-column prop="answer" label="答案" width="120" show-overflow-tooltip />
        </el-table>

        <el-card class="mt" shadow="never">
          <template #header><b>新增题目</b></template>
          <el-form label-width="90px">
            <el-form-item label="学科">
              <el-select v-model="newQ.subject" style="width: 200px">
                <el-option v-for="s in subjects" :key="s" :label="s" :value="s" />
              </el-select>
            </el-form-item>
            <el-form-item label="知识点"><el-input v-model="newQ.knowledge" style="width: 240px" /></el-form-item>
            <el-form-item label="题型">
              <el-select v-model="newQ.type" style="width: 160px">
                <el-option label="单选" value="single" />
                <el-option label="判断" value="judge" />
                <el-option label="简答" value="short" />
              </el-select>
            </el-form-item>
            <el-form-item label="难度">
              <el-select v-model="newQ.difficulty" style="width: 160px">
                <el-option label="简单" value="easy" />
                <el-option label="中等" value="medium" />
                <el-option label="较难" value="hard" />
              </el-select>
            </el-form-item>
            <el-form-item label="题干"><el-input v-model="newQ.stem" type="textarea" :rows="2" /></el-form-item>
            <el-form-item v-if="newQ.type === 'single'" label="选项">
              <el-input v-model="newQ.options" type="textarea" :rows="3"
                placeholder="用 || 分隔，例如：A. 互斥||B. 占有且等待||C. 不可剥夺||D. 优先级反转" />
            </el-form-item>
            <el-form-item label="答案"><el-input v-model="newQ.answer" style="width: 240px" placeholder="单选填字母，判断填 正确/错误" /></el-form-item>
            <el-form-item label="解析"><el-input v-model="newQ.analysis" type="textarea" :rows="2" /></el-form-item>
            <el-form-item label="关键词">
              <el-input v-model="newQ.keywords" placeholder="简答题用，逗号分隔" style="width: 320px" />
            </el-form-item>
            <el-button type="primary" :loading="savingQ" @click="saveQuestion">保存题目</el-button>
          </el-form>
        </el-card>
      </el-tab-pane>

      <!-- 班级数据 -->
      <el-tab-pane label="班级数据" name="stats">
        <div class="row">
          <el-button :loading="loadingStats" @click="loadStats">刷新班级数据</el-button>
          <span v-if="stats" class="hint">{{ stats.note }}</span>
        </div>
        <div v-if="stats" class="stats">
          <el-card shadow="never"><div class="num">{{ stats.studentCount }}</div><div class="lbl">学生数</div></el-card>
          <el-card shadow="never"><div class="num">{{ stats.qaCount }}</div><div class="lbl">累计提问</div></el-card>
          <el-card shadow="never"><div class="num">{{ stats.submissionCount }}</div><div class="lbl">练习提交</div></el-card>
          <el-card shadow="never"><div class="num">{{ stats.questionCount }}</div><div class="lbl">作答题目</div></el-card>
          <el-card shadow="never"><div class="num">{{ stats.accuracy }}%</div><div class="lbl">平均正确率</div></el-card>
          <el-card shadow="never"><div class="num">{{ stats.manualPending }}</div><div class="lbl">待复核答卷</div></el-card>
        </div>
        <el-table v-if="stats && stats.weakPoints.length" :data="stats.weakPoints" border size="small" class="mt">
          <el-table-column prop="knowledge" label="知识点" />
          <el-table-column prop="total" label="涉及题量" width="110" />
          <el-table-column prop="accuracy" label="班级正确率(%)" width="140" />
        </el-table>
      </el-tab-pane>

      <!-- 答疑运营：入口二维码 + 高频问题 + 日志导出 -->
      <el-tab-pane label="答疑运营" name="ops">
        <el-alert type="info" :closable="false" show-icon
          title="课前把入口二维码放进预习材料，课后附在作业里；课中看“今日高频问题”调整讲授重点；每周导出一次提问日志。" />

        <el-card class="mt" shadow="never">
          <template #header><b>答疑入口二维码（可打印/贴进预习材料与作业）</b></template>
          <div class="row">
            <el-radio-group v-model="entry.useLan" @change="refreshQr">
              <el-radio-button :value="true">局域网地址（学生手机扫码用）</el-radio-button>
              <el-radio-button :value="false">本机地址（自己电脑打开）</el-radio-button>
            </el-radio-group>
            <el-button @click="refreshQr">刷新</el-button>
          </div>
          <div class="qrbox">
            <img v-if="qrDataUrl" :src="qrDataUrl" alt="答疑入口二维码" class="qr" />
            <div class="qrinfo">
              <div class="qrurl">{{ currentEntryUrl }}</div>
              <div class="hint">{{ entry.tip }}</div>
              <div class="row">
                <el-button size="small" @click="copyText(entryText)">复制入口文案</el-button>
                <el-button size="small" @click="downloadQr">下载二维码 PNG</el-button>
              </div>
              <div class="hint">若学生扫码打不开：确认手机与电脑在同一校园网，或改用学校统一域名部署。</div>
            </div>
          </div>
        </el-card>

        <el-card class="mt" shadow="never">
          <template #header>
            <b>高频问题看板</b>
            <el-select v-model="hotDays" size="small" class="ml8" style="width: 120px" @change="loadHot">
              <el-option label="今天" :value="1" />
              <el-option label="近 7 天" :value="7" />
              <el-option label="近 30 天" :value="30" />
            </el-select>
            <el-button link type="primary" class="ml8" @click="loadHot">刷新</el-button>
          </template>
          <div v-if="hot" class="row">
            <span class="hint">{{ hot.from }} 至 {{ hot.to }}：共 {{ hot.total }} 次提问，{{ hot.distinct }} 个不同问题</span>
            <el-tag v-if="hot.missCount" type="warning" size="small">其中 {{ hot.missCount }} 个问题没命中课程资料，建议补资料或补问答对</el-tag>
            <el-tag v-else type="success" size="small">全部命中课程资料</el-tag>
          </div>
          <el-table :data="hot ? hot.items : []" border size="small" class="mt">
            <el-table-column type="index" width="55" />
            <el-table-column prop="question" label="问题" />
            <el-table-column prop="count" label="次数" width="70" />
            <el-table-column label="最近提问" width="160">
              <template #default="{ row }">{{ fmt(row.lastAt) }}</template>
            </el-table-column>
            <el-table-column label="命中资料" width="100">
              <template #default="{ row }">
                <el-tag :type="row.hit ? 'success' : 'warning'" size="small">{{ row.hit ? '已命中' : '未命中' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="locator" label="出处" />
          </el-table>
        </el-card>

        <el-card class="mt" shadow="never">
          <template #header><b>每周导出提问日志</b></template>
          <div class="row">
            <el-select v-model="exportDays" style="width: 140px">
              <el-option label="近 7 天" :value="7" />
              <el-option label="近 14 天" :value="14" />
              <el-option label="近 30 天" :value="30" />
            </el-select>
            <el-button type="primary" :loading="exporting" @click="exportLog">导出 CSV</el-button>
            <span class="hint">列：提问时间 / 提问账号 / 问题 / 是否命中课程资料 / 出处，Excel 可直接打开。</span>
          </div>
        </el-card>
      </el-tab-pane>

      <!-- 数据与评价 -->
      <el-tab-pane label="数据与评价" name="eval">
        <div class="row">
          <el-select v-model="evalDays" style="width: 130px" @change="loadMetrics">
            <el-option label="近 7 天" :value="7" />
            <el-option label="近 30 天" :value="30" />
          </el-select>
          <el-button :loading="loadingMetrics" @click="loadMetrics">刷新数据</el-button>
          <span class="hint">基线：答疑准确率 ≥ 85%、转人工率 ≤ 10%、学生满意度 ≥ 80%</span>
        </div>

        <div v-if="m" class="stats">
          <el-card shadow="never"><div class="num">{{ m.total }}</div><div class="lbl">提问数</div></el-card>
          <el-card shadow="never"><div class="num">{{ m.repeat }}</div><div class="lbl">重复提问数</div></el-card>
          <el-card shadow="never"><div class="num">{{ m.handoff }}</div><div class="lbl">转人工数（{{ m.handoffRate }}%）</div></el-card>
          <el-card shadow="never"><div class="num">{{ m.bad }}</div><div class="lbl">差评数</div></el-card>
          <el-card shadow="never">
            <div class="num">{{ m.accuracy === null ? '—' : m.accuracy + '%' }}</div>
            <div class="lbl">答疑准确率（抽检 {{ m.sampled }} 条）</div>
          </el-card>
          <el-card shadow="never">
            <div class="num">{{ m.satisfaction === null ? '—' : m.satisfaction + '%' }}</div>
            <div class="lbl">学生满意度（好评 {{ m.good }} / 差评 {{ m.bad }}）</div>
          </el-card>
        </div>

        <el-card class="mt" shadow="never">
          <template #header>
            <b>每周人工抽检 10 条对话</b>
            <span class="hint ml8">优先抽差评与转人工，已抽过的不再重复出现</span>
          </template>
          <div class="row">
            <el-button :loading="loadingSamples" @click="loadSamples">抽 10 条待检对话</el-button>
            <span class="hint">判定标准：答案与课程资料一致、出处能对上 → 准确；答偏、无出处、事实错误 → 不准确。</span>
          </div>
          <el-table v-if="samples.length" :data="samples" border size="small">
            <el-table-column prop="question" label="学生问题" width="220" />
            <el-table-column prop="answer" label="回答摘要" />
            <el-table-column prop="locator" label="出处" width="230" />
            <el-table-column label="判定" width="170">
              <template #default="{ row }">
                <el-button size="small" type="success" plain @click="mark(row, 'accurate')">准确</el-button>
                <el-button size="small" type="danger" plain @click="mark(row, 'inaccurate')">不准确</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>

        <el-card class="mt" shadow="never">
          <template #header><b>1 页周报</b></template>
          <div class="row">
            <el-button type="primary" :loading="loadingReport" @click="genReport">生成周报</el-button>
            <el-button :disabled="!report" @click="downloadReport">下载 Markdown</el-button>
            <span class="hint">内容：核心数据 + 高频问题 + 待补资料 + 下周优化点，可直接粘进周报文档。</span>
          </div>
          <pre v-if="report" class="report">{{ report.markdown }}</pre>
        </el-card>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import QRCode from 'qrcode'
import { api } from '../api.js'

const subjects = ['操作系统', '计算机网络', '数据结构与算法', '数据库基础', '计算机组成原理',
  '软件工程', '程序设计语言基础', '机器学习入门']
const tab = ref('prepare')

/**
 * Element Plus 的表格在隐藏的 tab 里挂载时拿到的高度是 0，
 * 切回来只显示表头不显示数据行（题库的 max-height 表格必现）。
 * 切 tab 后强制重算一次布局即可。
 */
const bankTable = ref(null)
function relayout(name) {
  nextTick(() => {
    if (bankTable.value && bankTable.value.doLayout) bankTable.value.doLayout()
  })
  // 进入页签时按需拉数据，避免看到"只有一个刷新按钮"的空页面
  if (name === 'stats' && !stats.value) loadStats()
  if (name === 'eval' && !m.value) loadMetrics()
  if (name === 'ops' && !hot.value) loadHot()
}

/** 题型中英文映射：题库列表与试卷题目共用。缺失时返回原值，避免整表渲染报错。 */
function typeText(t) {
  return { single: '单选', judge: '判断', short: '简答', multi: '多选', essay: '简答' }[t] || t || '-'
}

// 备课
const plan = ref({ subject: '操作系统', topic: '死锁', minutes: 45 })
const planResult = ref(null)
const loadingPlan = ref(false)
const cw = ref({ topic: '死锁' })
const courseware = ref(null)
const coursewareText = ref('')
const loadingCw = ref(false)
const syl = ref({ course: '操作系统', weeks: 8 })
const syllabus = ref(null)
const loadingSyl = ref(false)

// 组卷
const paperForm = ref({ title: '单元测验', subject: '操作系统', difficulty: 'mixed', singleCount: 4, judgeCount: 2, shortCount: 1 })
const creatingPaper = ref(false)
const createdPaper = ref(null)
const papers = ref([])
const paperDialog = ref(false)
const paperQuestions = ref([])
const currentPaper = ref({})
const subDialog = ref(false)
const subs = ref([])

// 题库
const bankSubject = ref('操作系统')
const questions = ref([])
const newQ = ref({ subject: '操作系统', knowledge: '', type: 'single', difficulty: 'easy', stem: '', options: '', answer: '', analysis: '', keywords: '' })
const savingQ = ref(false)

// 班级数据
const stats = ref(null)
const loadingStats = ref(false)

// 答疑运营
const entry = ref({ useLan: true, lanUrl: '', localUrl: '', tip: '' })
const qrDataUrl = ref('')
const hot = ref(null)
const hotDays = ref(1)
const exportDays = ref(7)
const exporting = ref(false)

// 数据与评价
const evalDays = ref(7)
const m = ref(null)
const loadingMetrics = ref(false)
const samples = ref([])
const loadingSamples = ref(false)
const report = ref(null)
const loadingReport = ref(false)

const currentEntryUrl = computed(() =>
  entry.value.useLan ? (entry.value.lanUrl || 'http://localhost:5173/') : (entry.value.localUrl || 'http://localhost:5173/'))
const entryText = computed(() =>
  `【${'课程答疑入口'}】遇到问题随时问 AI 助教：${currentEntryUrl.value} ，用学号账号登录即可提问，答案会标注课程资料出处。`)

onMounted(() => {
  loadQuestions()
  loadPapers()
  loadEntry()
  loadHot()
  loadMetrics()
})

async function genPlan() {
  loadingPlan.value = true
  try {
    planResult.value = await api.lessonPlan(plan.value)
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loadingPlan.value = false
  }
}

async function genCourseware() {
  loadingCw.value = true
  try {
    courseware.value = await api.courseware({ subject: plan.value.subject, topic: cw.value.topic })
    coursewareText.value = courseware.value.slides
      .map((s, i) => `第 ${i + 1} 页 ${s.title}\n` + s.bullets.map(it => '- ' + it).join('\n'))
      .join('\n\n')
    ElMessage.success('课件大纲已生成')
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loadingCw.value = false
  }
}

async function genSyllabus() {
  loadingSyl.value = true
  try {
    syllabus.value = await api.syllabus(syl.value)
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loadingSyl.value = false
  }
}

async function createPaper() {
  creatingPaper.value = true
  try {
    createdPaper.value = await api.createPaper(paperForm.value)
    ElMessage.success('试卷已生成')
    loadPapers()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    creatingPaper.value = false
  }
}

async function loadPapers() {
  try {
    papers.value = await api.listPapers()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function openPaper(row) {
  currentPaper.value = row
  const d = await api.paperDetail(row.id)
  paperQuestions.value = d.questions
  paperDialog.value = true
}

async function openSubs(row) {
  currentPaper.value = row
  subs.value = await api.paperSubmissions(row.id)
  subDialog.value = true
}

async function confirm(row) {
  try {
    await api.confirmSubmission(row.id, {})
    ElMessage.success('已确认分数')
    subs.value = await api.paperSubmissions(currentPaper.value.id)
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function loadQuestions() {
  try {
    questions.value = await api.questions(bankSubject.value)
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function saveQuestion() {
  if (!newQ.value.stem.trim()) {
    ElMessage.warning('请填写题干')
    return
  }
  savingQ.value = true
  try {
    await api.createQuestion(newQ.value)
    ElMessage.success('题目已保存')
    newQ.value = { ...newQ.value, stem: '', options: '', answer: '', analysis: '', keywords: '' }
    loadQuestions()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    savingQ.value = false
  }
}

async function loadStats() {
  loadingStats.value = true
  try {
    stats.value = await api.classStats()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loadingStats.value = false
  }
}

async function copyText(text) {
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('已复制到剪贴板')
  } catch (e) {
    ElMessage.warning('浏览器未授权剪贴板，请手动选择复制')
  }
}

// ---- 答疑运营 ----
async function loadEntry() {
  try {
    entry.value = { ...entry.value, ...(await api.entryInfo(5173)) }
    refreshQr()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function refreshQr() {
  try {
    qrDataUrl.value = await QRCode.toDataURL(currentEntryUrl.value, { width: 300, margin: 1 })
  } catch (e) {
    ElMessage.error('二维码生成失败：' + e.message)
  }
}

function downloadQr() {
  if (!qrDataUrl.value) return
  const a = document.createElement('a')
  a.href = qrDataUrl.value
  a.download = '答疑入口二维码.png'
  a.click()
}

async function loadHot() {
  try {
    hot.value = await api.hotQuestions(hotDays.value)
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function exportLog() {
  exporting.value = true
  try {
    const blob = await api.exportQuestionLog(exportDays.value)
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `提问日志-近${exportDays.value}天-${new Date().toISOString().slice(0, 10)}.csv`
    a.click()
    URL.revokeObjectURL(url)
    ElMessage.success('已导出 CSV')
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    exporting.value = false
  }
}

function fmt(t) {
  if (!t) return ''
  return String(t).replace('T', ' ').slice(0, 16)
}

// ---- 数据与评价 ----
async function loadMetrics() {
  loadingMetrics.value = true
  try {
    m.value = await api.metrics(evalDays.value)
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loadingMetrics.value = false
  }
}

async function loadSamples() {
  loadingSamples.value = true
  try {
    samples.value = await api.reviewSamples(30, 10)
    if (!samples.value.length) ElMessage.info('近 30 天的对话都已抽检过，暂无待检样本')
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loadingSamples.value = false
  }
}

async function mark(row, verdict) {
  let note = ''
  if (verdict === 'inaccurate') {
    try {
      const r = await ElMessageBox.prompt('请写一句问题原因（可留空）', '标记为不准确', {
        confirmButtonText: '提交',
        cancelButtonText: '取消',
        inputPlaceholder: '例如：答非所问 / 出处对不上 / 事实错误'
      })
      note = r.value || ''
    } catch (e) {
      return
    }
  }
  try {
    await api.submitReview({ qaId: row.qaId, verdict, note })
    samples.value = samples.value.filter(s => s.qaId !== row.qaId)
    loadMetrics()
    ElMessage.success('已记录抽检结果')
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function genReport() {
  loadingReport.value = true
  try {
    report.value = await api.weeklyReport(evalDays.value)
    ElMessage.success('周报已生成')
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loadingReport.value = false
  }
}

async function downloadReport() {
  try {
    const blob = await api.downloadWeeklyReport(evalDays.value)
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `答疑周报-${new Date().toISOString().slice(0, 10)}.md`
    a.click()
    URL.revokeObjectURL(url)
    ElMessage.success('周报已下载')
  } catch (e) {
    ElMessage.error(e.message)
  }
}
</script>

<style scoped>
.teach {
  background: #fff;
  border-radius: 8px;
  padding: 8px 16px 20px;
}
.row {
  display: flex;
  gap: 8px;
  align-items: center;
  flex-wrap: wrap;
  margin: 10px 0;
}
.mt {
  margin-top: 14px;
}
.ml8 {
  margin-left: 8px;
}
.hint {
  color: #909399;
  font-size: 12px;
}
.list {
  margin: 0;
  padding-left: 18px;
  line-height: 1.8;
}
.doc-title {
  font-weight: 600;
  font-size: 16px;
  margin: 6px 0 10px;
}
.sec {
  margin-bottom: 10px;
  line-height: 1.8;
}
.sec ul {
  margin: 2px 0;
  padding-left: 20px;
}
.stage {
  font-size: 13px;
  color: #606266;
  margin-top: 4px;
}
.stage-name {
  display: inline-block;
  min-width: 130px;
  color: #409eff;
}
.note {
  font-size: 12px;
  color: #909399;
  margin-top: 8px;
}
.qitem {
  margin-bottom: 12px;
  line-height: 1.7;
}
.stats {
  display: grid;
  grid-template-columns: repeat(6, 1fr);
  gap: 10px;
}
.stats .num {
  font-size: 20px;
  font-weight: 600;
  color: #409eff;
}
.stats .lbl {
  font-size: 12px;
  color: #909399;
}
.qrbox {
  display: flex;
  gap: 20px;
  align-items: center;
  flex-wrap: wrap;
}
.qr {
  width: 180px;
  height: 180px;
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 6px;
  background: #fff;
}
.qrinfo {
  min-width: 320px;
  flex: 1;
}
.qrurl {
  font-family: Consolas, monospace;
  font-size: 15px;
  color: #303133;
  margin-bottom: 4px;
}
.report {
  background: #f7f8fa;
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 12px 14px;
  font-size: 12.5px;
  line-height: 1.7;
  color: #303133;
  white-space: pre-wrap;
  word-break: break-word;
  max-height: 520px;
  overflow: auto;
}
</style>