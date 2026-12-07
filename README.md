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

1. 注册一个学生账号并登录；
2. 进入「课程资料」，上传一份 txt / md / pdf 课程资料；
3. 回到「智能问答」，针对资料内容提问；
4. 回答下方展示命中的参考来源。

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

## 六、接入真实模型的位置

RAG 三层均已抽象为接口，替换 `rag/impl/` 下的 Mock 实现即可：

- `EmbeddingClient`：替换为真实 Embedding 模型调用（OpenAI/通义/智谱 Embedding 或本地 bge 模型）；
- `VectorStore`：替换为向量库检索（Milvus/Chroma/pgvector 余弦相似度召回）；
- `LlmClient`：替换为真实大模型 API（DeepSeek/通义/智谱/Moonshot 等），按检索上下文生成自然语言答案。

上层 Controller、Service、前端无需改动。

## 七、合规与开源说明

- 本项目仅通过 Maven / npm 引入许可证明确允许的开源依赖（Apache-2.0、MIT、BSD 等），各依赖的许可证以其官方仓库为准；
- 项目代码为本人编写，未复制任何受版权保护的源码；上传的课程资料应确保本人有权使用，不得用于传播侵权内容；
- 调用第三方大模型 / Embedding 服务时，遵守对应服务商的服务条款与数据合规要求。

## 八、已验证的链路

注册 → 登录 → 上传文档（解析、切片、入库）→ 提问（检索召回 → Mock 生成）→ 查看历史，全链路在本机联调通过。
