# 校园 AI 助教（RAG）系统

基于检索增强生成（RAG）的校园课程问答助手：学生上传课程资料后，可基于资料内容提问，系统检索相关切片并生成带来源引用的答案。本仓库为**核心可运行版**，RAG 的向量化、检索、生成环节当前为 Mock 占位实现，接口与抽象接口已预留，接入真实模型后无需改动上层代码。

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
│   │   ├── model/                # 实体：User/Doc/Chunk/QaRecord
│   │   ├── repository/           # JDBC 数据访问
│   │   └── rag/                  # RAG 抽象接口 + impl/ Mock 实现
│   ├── src/main/resources/
│   │   ├── application.yml
│   │   └── schema.sql            # H2 初始化建表
│   └── pom.xml
├── rag-assistant-frontend/       # Vue3 前端
│   ├── src/
│   │   ├── api.js                # 接口封装
│   │   ├── App.vue               # 登录、问答、资料管理页面
│   │   ├── admin/                # 后台管理面板：用户管理 / 资料审核 / 问答统计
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
