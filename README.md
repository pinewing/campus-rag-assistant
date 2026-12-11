# 校园 AI 助教（RAG）系统

基于检索增强生成（RAG）的校园课程问答助手：学生上传课程资料后，可基于资料内容提问，系统检索相关切片并生成带来源引用的答案。本仓库为**核心可运行版**，RAG 的向量化、检索、生成环节当前为 Mock 占位实现，接口与抽象接口已预留，接入真实模型后无需改动上层代码。

在课程问答之外，系统按**四类角色**补充了可运行的业务功能（全部本地计算，不依赖远程模型）：

| 角色 | 能做什么 | 局限说明 |
| --- | --- | --- |
| 学生学习 | 24 小时答疑、知识点四步拆解（定义/要点/易错/练习）、适配练习推荐、自动批改、错题本、学习体检报告 | 简答题按关键词命中率初评，标注“需教师复核” |
| 教师教学 | 教案、课件大纲、教学大纲、题库管理、自动组卷、答卷查看与分数确认、班级学习数据 | 生成内容为“资料 + 模板”结构化草稿；班级数据仅取自平台内提问与练习，不含摄像头或人脸识别 |
| 校园办事 | 11 类常见问题知识库检索、办事工单提交与处理进度 | 知识库为示例条目，正式使用需换成校级制度文件 |
| 科研写作 | 示例文献检索、GB/T 7714 引文生成、参考文献格式检查、语句润色 | 文献库为 10 条示例数据；润色为规则级，不做语义改写与翻译 |

## 一、技术栈

| 层 | 技术 |
| --- | --- |
| 后端 | Java 11、Spring Boot 2.7、Spring JDBC、H2 内嵌数据库 |
| 前端 | Vue 3、Vite 5、Element Plus |
| 文档解析 | Apache PDFBox 2.0（PDF 文本抽取） |
| 预留扩展 | 真实 Embedding 模型、向量库（Milvus/Chroma/pgvector）、大模型 API |

## 二、目录结构

```
校园AI助教/
├── rag-assistant-backend/        # Spring Boot 后端
│   ├── src/main/java/com/school/rag/
│   │   ├── common/               # 统一响应、业务异常、全局异常处理
│   │   ├── config/               # 跨域配置
│   │   ├── auth/                 # 注册、登录、Token 服务
│   │   ├── user/  doc/  chat/    # 用户、文档入库、问答模块
│   │   ├── admin/                # 后台管理：用户管理、资料审核、问答统计
│   │   ├── learn/                # 学生学习：拆解、推荐、批改、错题本、学习报告
│   │   ├── teach/                # 教师教学：教案、课件、大纲、题库、组卷、班级数据
│   │   ├── campus/               # 校园办事：FAQ 检索、工单
│   │   ├── research/             # 科研写作：文献检索、引文、格式检查、润色
│   │   ├── data/                 # 种子数据：题库、校园 FAQ、示例文献
│   │   ├── model/                # 实体：User/Doc/Chunk/QaRecord/Question/Paper/Submission/Ticket/CampusFaq/RefDoc
│   │   ├── repository/           # JDBC 数据访问
│   │   └── rag/                  # RAG 抽象接口 + impl/ Mock 实现
│   ├── src/main/resources/
│   │   ├── application.yml
│   │   └── schema.sql            # H2 初始化建表
│   └── pom.xml
├── rag-assistant-frontend/       # Vue3 前端
│   ├── src/
│   │   ├── api.js                # 接口封装
│   │   ├── App.vue               # 登录、角色导航、智能问答、资料管理
│   │   ├── admin/                # 后台管理面板：用户管理 / 资料审核 / 问答统计
│   │   ├── learn/                # 学习中心：知识点拆解 / 练习批改 / 错题本 / 学习报告
│   │   ├── teach/                # 教师工作台：备课 / 组卷批阅 / 题库 / 班级数据
│   │   ├── campus/               # 校园服务：FAQ 检索 / 工单
│   │   ├── research/             # 科研写作：文献检索与引文 / 格式检查 / 润色
│   │   └── main.js
│   └── package.json
├── schema/
│   └── schema-mysql.sql          # MySQL 8 建表脚本（可选切换）
└── docs/
    └── 设计说明.md
```

## 三、环境要求

- JDK 11
- Maven 3.8+
- Node.js 18+（推荐 20/22）
- 无需安装外部数据库：默认使用 H2 内存库，重启后数据清空；演示/生产可切换 MySQL 8

## 四、启动步骤

### 0. 一键启动（推荐）

```powershell
pwsh -File .\scripts\启动系统.ps1
```

会以独立进程拉起后端（8080）与前端（5173），等两端就绪后自动打开 `http://localhost:5173/`。关掉脚本窗口不会影响服务；重复执行会跳过已在运行的端。停止用 `pwsh -File .\scripts\停止系统.ps1`。

> 不要用会话里的临时子进程方式启动：父进程一退出（比如按了 Ctrl+C），端口会被一起回收，浏览器就变成"无法连接"。

### 1. 启动后端

```bash
cd rag-assistant-backend
mvn spring-boot:run
```

后端默认监听 `http://localhost:8080`。

### 2. 启动前端

```bash
cd rag-assistant-frontend
npm install
npm run dev
```

浏览器访问 `http://localhost:5173`。

### 3. 体验流程

> 系统已内置 8 份原创课程资料（操作系统、计算机网络、数据结构与算法、数据库基础、计算机组成原理、程序设计语言基础、软件工程、机器学习入门），后端启动时自动导入并直接置为已通过（approved），无需审核即可在问答中召回。

1. 注册一个学生账号并登录；
2. 进入「课程资料」，可查看内置资料；也可上传一份 txt / md / pdf 课程资料（上传后为待审核状态）；
3. 用管理员账号 `admin / 123456` 登录，在「后台管理 → 资料审核」中通过自己上传的资料；
4. 回到学生端「智能问答」，针对资料内容提问，回答下方展示命中的参考来源。

> 种子管理员账号由 `schema.sql` 在初始化时写入，仅供核心演示；生产环境应改用哈希密码并通过独立初始化流程创建。

### 4. 演示账号与角色入口

| 账号 | 密码 | 角色 | 登录后默认页面 |
| --- | --- | --- | --- |
| `stu01` / `stu02` / `stu03` | `123456` | 学生 | 智能问答（可切换学习中心、校园服务、科研写作、课程资料） |
| `tea01` | `123456` | 教师 | 教师工作台（可切换智能问答、校园服务、科研写作、课程资料） |
| `admin` | `123456` | 管理员 | 后台管理（另可见学生视图、教师工作台等全部入口） |

题库（约 30 题）、校园 FAQ（20 条）、示例文献（10 条）均由 `SeedDataLoader` 在表为空时自动导入；H2 为内存库，重启会重建种子数据，但上传资料与练习记录不保留。

## 五、接口清单

| 方法 | 路径 | 说明 | 鉴权 |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | 注册，body：`{username,password,role?}` | 否 |
| POST | `/api/auth/login` | 登录，body：`{username,password}`，返回 token | 否 |
| GET | `/api/user/me` | 当前登录用户信息 | 是（Header `X-Token`） |
| POST | `/api/docs/upload` | 上传资料（multipart：file、title） | 是 |
| GET | `/api/docs` | 资料列表 | 是 |
| GET | `/api/docs/{id}/chunks` | 查看某份资料的切片 | 是 |
| POST | `/api/chat/ask` | 提问，body：`{question}`，返回答案与来源 | 是 |
| GET | `/api/chat/history` | 当前用户问答历史 | 是 |

### 后台管理接口（需管理员角色）

| 方法 | 路径 | 说明 | 鉴权 |
| --- | --- | --- | --- |
| GET | `/api/admin/users` | 用户列表（脱敏，不返回密码） | 管理员 |
| PUT | `/api/admin/users/{id}/role` | 修改角色，body：`{role: student/admin}` | 管理员 |
| GET | `/api/admin/docs?status=` | 资料列表，可按 `pending/approved/rejected` 筛选 | 管理员 |
| PUT | `/api/admin/docs/{id}/review` | 审核，body：`{status: approved/rejected}` | 管理员 |
| GET | `/api/admin/stats` | 聚合统计：用户/资料/切片/问答数与各状态计数 | 管理员 |
| GET | `/api/admin/qa?limit=` | 最近问答记录 | 管理员 |

**资料审核状态口径**：学生上传的资料默认为 `pending`（待审核）；只有 `approved`（已通过）资料的切片才会进入问答检索，`rejected`（已驳回）与待审核资料不参与召回。

### 学生学习接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/learn/explain?question=` | 知识点四步拆解，返回 steps 与 sources |
| GET | `/api/learn/recommend?knowledge=&subject=&count=` | 推荐练习 |
| POST | `/api/learn/submit` | 提交作答并批改，body：`{paperId, questionIds[], answers{}}` |
| GET | `/api/learn/wrong-book` | 错题本（按知识点归类） |
| GET | `/api/learn/report` | 学习体检报告 |
| GET | `/api/learn/submissions` | 我的练习记录 |

### 教师教学接口（teacher / admin）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/teach/lesson-plan` | 生成教案，body：`{subject, topic, minutes}` |
| POST | `/api/teach/courseware` | 生成课件大纲，body：`{subject, topic}` |
| POST | `/api/teach/syllabus` | 生成教学大纲，body：`{course, weeks}` |
| GET/POST | `/api/teach/questions` | 题库查询 / 新增题目 |
| POST | `/api/teach/papers` | 自动组卷 |
| GET | `/api/teach/papers`、`/api/teach/papers/{id}`、`/api/teach/papers/{id}/submissions` | 试卷列表、试卷详情、答卷列表 |
| POST | `/api/teach/submissions/{id}/confirm` | 教师确认分数 |
| GET | `/api/teach/class-stats` | 班级学习数据（正确率、待复核、薄弱知识点） |
| GET | `/api/teach/hot-questions?days=1` | 高频问题看板：问题、次数、是否命中资料、出处 |
| GET | `/api/teach/question-log?days=7` | 导出提问日志 CSV（时间、账号、问题、命中、出处） |
| GET | `/api/teach/entry-info?port=5173` | 答疑入口地址（本机 + 局域网），供生成二维码 |
| GET | `/api/teach/metrics?days=7` | 提问数、重复提问数、转人工数、差评数、准确率、满意度 |
| GET | `/api/teach/review-samples?days=30&limit=10` | 待抽检对话（优先差评与转人工） |
| POST | `/api/teach/review` | 提交抽检结论，body：`{qaId, verdict: accurate\|inaccurate, note}` |
| GET | `/api/teach/weekly-report?days=7` | 生成 1 页周报（Markdown） |
| GET | `/api/teach/weekly-report.md?days=7` | 下载周报 Markdown 文件 |
| POST | `/api/chat/feedback` | 学生对回答评价，body：`{qaId, rating: 1\|-1, comment}` |
| POST | `/api/chat/handoff` | 学生转人工，body：`{qaId, reason}` |

### 校园服务接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/campus/categories` | FAQ 分类 |
| GET | `/api/campus/faq?q=&category=` | FAQ 检索 |
| POST | `/api/campus/tickets` | 提交工单 |
| GET | `/api/campus/tickets` | 我的工单 |
| GET | `/api/campus/tickets/all` | 全部工单（管理员） |
| PUT | `/api/campus/tickets/{id}` | 处理工单（管理员） |

### 科研写作接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/research/search?q=&kind=` | 示例文献检索 |
| POST | `/api/research/citation` | 生成 GB/T 7714 引文，body：`{authors,title,year,source,kind}` |
| POST | `/api/research/check` | 参考文献格式检查，body：`{text}` |
| POST | `/api/research/polish` | 语句润色，body：`{text}` |


## 六、接入真实模型的位置

RAG 三层均已抽象为接口，替换 `rag/impl/` 下的 Mock 实现即可：

- `EmbeddingClient`：替换为真实 Embedding 模型调用（OpenAI/通义/智谱 Embedding 或本地 bge 模型）；
- `VectorStore`：替换为向量库检索（Milvus/Chroma/pgvector 余弦相似度召回）；
- `LlmClient`：替换为真实大模型 API（DeepSeek/通义/智谱/Moonshot 等），按检索上下文生成自然语言答案。

上层 Controller、Service、前端无需改动。

### 远程大模型配置（RemoteLlmClient）

后端已内置一个 OpenAI 兼容的远程大模型客户端 `RemoteLlmClient`，无需改代码即可切换：

1. 在对应服务商控制台申请 API Key；
2. 设置环境变量 `LLM_API_KEY` 为该 Key（不要写进仓库）；
3. 修改 `application.yml` 的 `llm` 段：
   - `llm.enabled: true` 启用远程大模型（默认 `false`，走本地 Mock 兜底）；
   - `llm.base-url`、`llm.model` 按下表填写；
4. 重启后端生效。

| 服务商 | base-url | 示例 model |
| --- | --- | --- |
| DeepSeek | `https://api.deepseek.com/v1` | `deepseek-flash` |
| 通义百炼（兼容模式） | `https://dashscope.aliyuncs.com/compatible-mode/v1` | `qwen-plus` |
| 智谱 GLM | `https://open.bigmodel.cn/api/paas/v4` | `glm-4-flash` |
| Moonshot | `https://api.moonshot.cn/v1` | `moonshot-v1-8k` |

**调用确认与额度保护**：
- 当前 `llm.enabled: false`，全程走本地 Mock / 内置知识兜底，不发起任何远程请求、不产生费用；前端不弹模型选择框；
- 启用远程后，前端提交问题前可弹确认框：选「用大模型回答」才调用远程付费模型，选「本地兜底回答」则走本地兜底；后端按 `useRemoteLlm` 选择客户端；
- 后端识别到余额/额度不足、欠费或鉴权失败时，会自动熔断远程调用并切回本地兜底，后续不再继续发起远程请求，避免超额扣费；
- 远程调用失败时降级为提示文案，不会中断问答。Embedding 与向量检索当前仍是 Mock，如需语义检索质量，再按上表同款方式替换 `EmbeddingClient` / `VectorStore`。

### 问答兜底策略

问答不强制依赖已上传资料，回答按以下优先级生成：

1. **资料召回（RAG 优先）**：命中已审核资料切片时，基于资料片段拼装答案并附参考来源；
2. **内置知识表**：资料无召回时，先匹配本地内置的计算机基础通用问答（`MockKnowledgeBase`），命中即直接作答；
3. **友好兜底**：两者都未命中时给出提示，引导换个问法或上传资料，不再阻断问答流程。

> 内置知识表仅覆盖常见基础概念的离线兜底；开放域的自然语言回答需接入真实大模型后实现。

## 七、合规与开源说明

- 本项目仅通过 Maven / npm 引入许可证明确允许的开源依赖（Apache-2.0、MIT、BSD 等），各依赖的许可证以其官方仓库为准；
- 项目代码为本人编写，未复制任何受版权保护的源码；上传的课程资料应确保本人有权使用，不得用于传播侵权内容；
- 调用第三方大模型 / Embedding 服务时，遵守对应服务商的服务条款与数据合规要求。

## 八、已验证的链路

注册 → 登录 → 上传文档（解析、切片、入库，默认待审核）→ 管理员审核通过 → 提问（仅召回已通过资料切片 → Mock 生成）→ 查看历史，全链路在本机联调通过。后台管理的用户列表/角色切换、资料审核（通过/驳回/状态筛选）、问答统计（计数卡片 + 最近记录）与越权拒绝均已验证。

四类角色链路同样已在本机验证：

- 学生：拆解“死锁/TCP 三次握手/过拟合/ACID/快速排序”均返回四步内容与来源；抽题 → 作答 → 自动批改（简答标注待复核）→ 错题本 → 学习报告数据一致；
- 教师：教案、课件、大纲生成；组卷 5 题 → 学生提交 → 教师查看答卷 → 确认分数；班级统计正确率与薄弱知识点与作答记录一致；
- 校园：分类筛选、关键词检索（如“报销”）召回对应 FAQ；工单提交 → 管理员改状态与回复；
- 科研：文献检索、引文导出、格式检查、润色均返回结构化结果，并在页面注明数据来源与能力边界。

## 九、知识底座与出处定位

内置知识底座由课程大纲、课程讲义、1 套习题集（20 题含解析）、近三年高频问答（25 条）组成，全部放在 `rag-assistant-backend/src/main/resources/sample-materials/`，启动时自动导入并置为已通过审核。资料整理规范、切片与检索规则、抽检口径详见 `docs/知识底座/README.md`。

问答链路现在会给出可追溯的出处：

- 切片阶段记录「所属小节 + 起止行号」，`t_chunk` 新增 `section`、`line_start`、`line_end` 三列；
- `/api/chat/ask` 返回的每条 `sources` 带 `section`、`lineStart`、`lineEnd` 与拼好的 `locator`，形如「计算机网络 · 四、传输层 · 第 12-13 行」；
- 答案正文在每条内容后附「出处：…」，学生端知识点拆解接口同样带出处；
- 问答型资料按空行段落切片，一条问答就是一个切片，出处能精确到该条的行号。

抽检：`pwsh -NoProfile -File .\scripts\知识底座抽检.ps1` 固定 20 题，验证「有出处 + 关键词命中 ≥60%」，当前 **20 / 20 通过**，报告见 `docs/知识底座/抽检报告.md`。

> 出处中的行号对应资料文本行号（原始 PDF 未保留页码映射）；检索为关键词匹配而非语义向量检索，同义改写问法覆盖有限，接入真实 Embedding 模型后可改善。

## 十、教学流程嵌入

教师端「答疑运营」页把 AI 助教接进日常教学，不额外建流程：

| 环节 | 系统支持 | 老师做什么 |
| --- | --- | --- |
| 课前 | 生成答疑入口二维码（局域网地址，可下载 PNG、复制文案） | 贴进预习讲义、班级群、课程平台作业说明 |
| 课中 | 今日 / 近 7 天高频问题看板，标出“未命中资料”的问题 | 课前 5 分钟看板，据此调整讲授重点 |
| 课后 | 学生随时提问，答案带出处；同一问题可反复问 | 作业说明附入口，收集集中提问做复习点 |
| 每周 | 一键导出提问日志 CSV（时间 / 账号 / 问题 / 是否命中 / 出处） | 看提问人数与未命中比例，补资料、调计划 |

完整的课前预习引导语、课中看板用法、每周复盘指标与一周试运行排期，见 `docs/教学流程/教学流程嵌入方案.md`（含验收记录表模板）。

## 十一、数据与评价

学生端每条回答下都有「👍 有用 / 👎 没用 / 转人工」，教师端「数据与评价」页把它们变成可执行的周报：

- **四个基础数据**：提问数、重复提问数（提问数 − 不同问法数）、转人工数、差评数；另算转人工率与满意度；
- **每周人工抽检 10 条**：系统优先抽差评与转人工的对话，教师判“准确/不准确”并写原因，准确率只按已抽检样本计算；
- **三个基线**：答疑准确率 ≥ 85%、转人工率 ≤ 10%、学生满意度 ≥ 80%；
- **1 页周报**：核心数据（带基线对比）+ 高频问题 Top 5 + 待补资料清单 + 下周优化点，一键下载 Markdown。

数据库已从内存库改为文件库（`rag-assistant-backend/data/ragdb`），提问、评价、抽检记录跨重启保留，才能按周统计。完整口径与一次真实的“周报 → 补知识库 → 复测”闭环，见 `docs/数据与评价/数据与评价方案.md` 与 `docs/数据与评价/答疑周报-2026-12-11.md`。

## 十二、管理端

`admin / 123456` 登录后进入独立的「管理端」，管人和管资料，不掺和教学业务。五个页签：

- **总览**：账号（分角色）、资料 / 切片、今日与近 7 天提问、转人工率、满意度、准确率，全部实时取自数据库；下方是最新 10 条问答；
- **用户管理**：搜索 + 角色筛选、新建账号、改角色、停用/启用、重置密码、删除；停用只挡登录、不删数据，且不能停用或删除最后一个管理员；
- **资料管理**：按状态筛选，通过/驳回、查看切片（含小节与行号）、删除（连切片一起删）、直接上传；
- **问答审计**：按关键词搜问题或回答正文，只读，用于复核差评与未命中；
- **系统信息**：当前是本地兜底还是远程模型、模型名、Key 是否注入、topK 与切片长度、数据库位置，以及提问日志 CSV 与周报 MD 的下载出口。

用户表新增 `enabled` 列（启动时 `ALTER TABLE ... ADD COLUMN IF NOT EXISTS` 自动补齐，旧库无需手工迁移）。接口与验收记录见 `docs/管理端/管理端使用说明.md`。

## 十三、三端划分

系统拆成学生端、教师端、后台管理端三个入口，登录卡片上直接选端：

- **入口与角色强一致**：登录请求带 `role`（student/teacher/admin），后端校验，走错入口提示"该账号属于 XX 端，请从对应入口登录"；
- **学生端**：智能问答（可评价/转人工）、学习中心、校园服务、科研写作、课程资料（只读，无上传按钮）；
- **教师端**：教师工作台（备课、组卷批阅、题库、班级数据、答疑运营、数据与评价）、课程资料（可上传）、校园服务（看全部工单并处理）、科研写作、答疑预览；
- **后台管理端**：只有"管理端"一个菜单，管用户、资料、问答审计与系统信息，不掺和教学业务。

同时修掉一个旧隐患：公开注册原来接受请求体里的 `role`，可以自助注册成管理员；现在注册一律建学生账号，教师与管理员只能由管理端创建。细节见 `docs/三端/三端划分说明.md`。
