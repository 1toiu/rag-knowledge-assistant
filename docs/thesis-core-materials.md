# 知识库问答系统毕业设计核心材料

本文档根据当前项目实际代码与实测结果整理（已更新至 2026-12-27），可用于毕业论文的需求分析、系统设计、系统实现、系统测试和总结展望等章节。项目题目：**基于 Spring Boot 的知识库问答系统设计与实现**，系统名称：**智库问答**。

## 1. 需求分析与功能模块

### 1.1 项目目标

传统大语言模型无法直接获取用户本地文档中的最新或私有知识。为了让个人或团队能够围绕私有资料进行规范化管理、检索和问答，本系统设计并实现了用户权限控制、文档导入与切分、结构化知识条目管理、分类与标签管理、知识检索、DeepSeek 智能问答、引用来源展示和个人问答历史管理等功能。

系统以完整、稳定、可解释的 Web 信息系统实现为重点，不进行复杂算法堆砌。关键词检索作为智能问答的稳定主链路，独立的 Python 向量检索服务作为对比实验模块，用于验证跨服务检索链路并对比不同检索方式的效果与耗时。

### 1.2 用户角色

系统区分**管理员（ADMIN）**和**普通用户（USER）**两种角色，并在后端通过拦截器统一校验接口权限：

- **普通用户（USER）**：可注册登录、修改个人密码、浏览原始文档和知识条目详情、按关键词/分类/标签筛选知识、执行关键词检索与向量检索调试、发起 DeepSeek 智能问答，并查看或清空**个人专属**的问答历史记录。
- **管理员（ADMIN）**：除拥有普通用户的全部能力外，还负责上传与删除知识文档、新增/编辑/删除知识条目（自动同步更新可检索内容）、管理分类与标签、查看系统用户列表并调整账号角色或启禁用状态。

### 1.3 功能需求

| 编号 | 功能名称 | 功能说明 |
| --- | --- | --- |
| F01 | 用户认证与密码安全 | 支持用户注册、登录、获取当前用户信息与修改密码，密码使用 PBKDF2WithHmacSHA256 加盐哈希存储 |
| F02 | 角色权限与用户管理 | 区分 ADMIN 与 USER 角色，后端拦截器强制鉴权；管理员可查看用户列表、切换角色和启禁用账号 |
| F03 | 文档上传与校验 | 管理员上传 TXT、MD 或 Markdown 文档（最大 5MB），校验空文件、扩展名、大小和同名冲突 |
| F04 | 文本解析与切分 | 按 UTF-8 解析文本并按 500 字符固定窗口 + 80 字符重叠切分为 Chunks，持久化保存 |
| F05 | 知识条目管理 | 管理员新增、修改、删除知识条目，保存后在同一事务内同步更新可检索 Chunks；支持按标题/分类/标签组合筛选 |
| F06 | 分类与标签管理 | 管理员维护知识分类与主题标签，知识条目支持单分类与多标签关联；删除分类或标签时保留知识正文 |
| F07 | 关键词检索与中文优化 | 基于词项提取与中文连续 2-gram 匹配召回 Top-K 片段（同时覆盖上传文档与知识条目） |
| F08 | 向量检索对比调试 | 调用 Python Embedding 服务计算 64 维哈希向量余弦相似度并返回 Top-K 对比结果 |
| F09 | 智能问答与引用溯源 | 将检索片段拼接为上下文调用 DeepSeek 生成回答，展示来源文件名、Chunk 编号、分数和预览 |
| F10 | 个人问答历史隔离 | 按 `user_id` 持久化保存提问、回答、模型与引用快照，不同账号互相隔离，支持回看与清空 |
| F11 | 门户与前端工作台 | 基于 Vue 3 + Element Plus 实现系统主页、登录注册、问答、条目、文档、分类标签、历史、用户与设置 9 类页面 |

### 1.4 非功能需求

| 类型 | 具体要求 |
| --- | --- |
| 易用性 | 基于 Element Plus 提供统一的表格、弹窗、筛选、加载态、空状态与操作确认提示 |
| 可靠性 | 对不合法文件、表单参数和越权操作进行校验，异常通过统一 `ApiResponse` 返回 |
| 可维护性 | 前端拆分统一请求层与 9 个业务页面组件；后端按 auth、document、knowledge、retrieval、chat、llm、embedding 分包 |
| 可扩展性 | H2 与 MySQL 8.1 通过 Spring Profile 无代码切换，Python Embedding 服务独立解耦 |
| 安全性 | 密码加盐哈希存储、无状态 HMAC-SHA256 Bearer Token 鉴权、禁用账号即时失效、API Key 通过环境变量注入 |
| 可追溯性 | 模型回答绑定结构化引用，问答历史保存引用快照，原文档删除后仍保留历史出处 |
| 兼容性 | 支持桌面端折叠侧边栏与移动端抽屉菜单，适配常见浏览器窗口宽度 |

### 1.5 功能模块图

```mermaid
flowchart TB
    S["智库问答系统"]
    S --> A["用户与权限模块"]
    S --> D["文档管理模块"]
    S --> K["知识条目与分类标签模块"]
    S --> Q["智能问答与检索模块"]
    S --> H["历史与系统管理模块"]

    A --> A1["注册登录与改密"]
    A --> A2["Bearer Token 拦截鉴权"]
    A --> A3["用户角色与启禁用管理"]

    D --> D1["文档上传与格式校验"]
    D --> D2["UTF-8 解析与 Chunk 切分"]
    D --> D3["文档列表、详情与级联删除"]

    K --> K1["知识条目 CRUD 与组合筛选"]
    K --> K2["编辑自动同步 Chunks"]
    K --> K3["分类管理与多标签管理"]

    Q --> Q1["关键词 2-gram Top-K 召回"]
    Q --> Q2["Python 向量相似度对比调试"]
    Q --> Q3["DeepSeek 上下文问答与引用展示"]

    H --> H1["按用户隔离的问答历史与回看"]
    H --> H2["系统主页概览与健康检查"]
```

## 2. 数据库表结构说明（11 张核心表）

### 2.1 数据库设计

系统默认提供 H2 本地开发/测试配置与 MySQL 8.1 正式配置，通过 `SPRING_PROFILES_ACTIVE=mysql` 切换，业务层统一使用 Spring `JdbcTemplate`。数据库严格按开题报告设计 **11 张表**：

- 文档与切片：`documents`、`document_chunks`
- 问答历史与引用快照：`chat_history`（含 `user_id` 实现隔离）、`chat_history_citations`
- 用户与权限：`users`、`roles`、`user_roles`
- 知识管理与组织：`categories`、`tags`、`knowledge_entries`、`knowledge_entry_tags`

```mermaid
erDiagram
    USERS ||--o{ USER_ROLES : has
    ROLES ||--o{ USER_ROLES : assigned_to
    USERS ||--o{ CHAT_HISTORY : asks
    CHAT_HISTORY ||--o{ CHAT_HISTORY_CITATIONS : records
    DOCUMENTS ||--o{ DOCUMENT_CHUNKS : contains
    CATEGORIES ||--o{ KNOWLEDGE_ENTRIES : classifies
    USERS ||--o{ KNOWLEDGE_ENTRIES : authors
    DOCUMENTS ||--o| KNOWLEDGE_ENTRIES : syncs
    KNOWLEDGE_ENTRIES ||--o{ KNOWLEDGE_ENTRY_TAGS : tagged_with
    TAGS ||--o{ KNOWLEDGE_ENTRY_TAGS : labels
```

### 2.2 关键外键与级联策略

| 关联关系 | 外键删除策略 | 设计目的 |
| --- | --- | --- |
| `document_chunks.document_id` → `documents.id` | `ON DELETE CASCADE` | 删除文档时自动清理切片，防止孤立碎片 |
| `chat_history_citations.history_id` → `chat_history.id` | `ON DELETE CASCADE` | 清空历史时同步清理引用快照 |
| `chat_history.user_id` → `users.id` | `ON DELETE CASCADE` | 关联提问用户实现问答历史隔离 |
| `user_roles` → `users` / `roles` | `ON DELETE CASCADE` | 删除用户或角色时自动清理关联关系 |
| `knowledge_entries.category_id` / `author_id` / `document_id` | `ON DELETE SET NULL` | 删除分类、作者或关联文档时保留有价值的知识正文 |
| `knowledge_entry_tags` → `knowledge_entries` / `tags` | `ON DELETE CASCADE` | 删除条目或标签时自动清理多对多关联行 |

## 3. 核心接口设计

系统接口统一使用 `/api` 前缀与 `ApiResponse` 统一响应结构。除 `/api/health`、`/api/auth/login`、`/api/auth/register` 外，均需携带 `Authorization: Bearer <token>` 请求头。

| 模块 | 请求方式与路径 | 权限要求 | 主要作用 |
| --- | --- | --- | --- |
| 健康检查 | `GET /api/health` | 公开 | 返回服务名与 `UP` 状态 |
| 认证 | `POST /api/auth/register`、`POST /api/auth/login` | 公开 | 注册普通用户 / 登录签发 Token |
| 认证 | `GET /api/auth/me`、`PUT /api/auth/password` | 已登录 | 获取当前用户信息 / 修改密码 |
| 用户管理 | `GET /api/users`、`PUT /api/users/{id}/role`、`PUT /api/users/{id}/status` | 管理员 | 查看用户、切换角色、启禁用账号 |
| 文档管理 | `GET /api/documents`、`GET /api/documents/{id}/chunks` | 已登录 | 查询已上传文档列表与切片详情 |
| 文档管理 | `POST /api/documents/upload`、`DELETE /api/documents/{id}` | 管理员 | 上传解析文档 / 级联删除文档 |
| 知识条目 | `GET /api/knowledge-entries`、`GET /api/knowledge-entries/{id}` | 已登录 | 按关键词/分类/标签筛选条目、查看详情 |
| 知识条目 | `POST / PUT / DELETE /api/knowledge-entries` | 管理员 | 新增、编辑、删除条目并同步更新 Chunks |
| 分类标签 | `GET /api/categories`、`GET /api/tags` | 已登录 | 查询分类与标签及关联条目数 |
| 分类标签 | `POST / PUT / DELETE /api/categories`、`/api/tags` | 管理员 | 新增、重命名、删除分类与标签 |
| 检索与问答 | `POST /api/retrieval/debug`、`POST /api/retrieval/vector-debug` | 已登录 | 关键词检索与向量检索对比调试 |
| 检索与问答 | `POST /api/chat`、`GET / DELETE /api/chat/history` | 已登录 | 执行 RAG 问答及查询/清空个人历史 |

## 4. 文本切分、知识条目同步与检索实现

### 4.1 固定窗口切分规则

- `chunkSize = 500`：每个 Chunk 最多 500 个字符。
- `overlap = 80`：相邻 Chunk 保留 80 个字符重叠，缓解切分边界割裂语义的问题。
- 在线新建或编辑知识条目时，在同一事务内将「标题 + 正文」复用 `ChunkService` 切分写入 `document_chunks`，并在 `documents` 中以 `extension = 'entry'` 标记；文档管理接口过滤 `extension <> 'entry'`，而检索服务扫描全部 `document_chunks`，实现上传文档与在线知识条目的统一召回。

### 4.2 关键词检索与问答流程

关键词检索对问题做小写化、中英文词项提取及中文 2-gram 切分，按词项出现频次累加计算得分并返回 Top-K：

```text
score(c, q) = Σ count(c, t),  t ∈ T
```

```mermaid
sequenceDiagram
    actor User as 登录用户
    participant Vue as Vue 3 + Element Plus
    participant Auth as AuthInterceptor
    participant Boot as Spring Boot
    participant DB as MySQL 8.1 / H2
    participant LLM as DeepSeek API

    User->>Vue: 输入问题并发送
    Vue->>Auth: POST /api/chat (Bearer Token)
    Auth->>DB: 校验 Token 与账号状态
    Auth->>Boot: 放行并注入当前用户
    Boot->>DB: 查询文档与知识条目 Chunks
    Boot->>Boot: 关键词 2-gram 匹配 Top-3
    Boot->>LLM: 问题 + 检索上下文 Prompt
    LLM-->>Boot: 生成回答
    Boot->>DB: 按 user_id 保存问答历史与引用快照
    Boot-->>Vue: 返回回答、模型与 citations
    Vue-->>User: 展示回答与可核对来源
```

## 5. 系统测试与实验分析

### 5.1 自动化测试结论

后端基于 JUnit 5、Spring Boot Test 与 MockMvc 编写 12 个测试类、共 **24 项自动化测试**，覆盖健康检查、认证注册改密、401/403 权限拦截、禁用账号旧 Token 即时失效、双用户问答历史隔离、文档上传校验与级联删除、知识条目 CRUD 与编辑同步检索、分类标签删除保留正文、关键词检索与向量检索 HTTP 协议兼容测试：

```text
Tests run: 24, Failures: 0, Errors: 0, Skipped: 0
Result: BUILD SUCCESS
```

前端基于 Vite + Vue 3 + Element Plus 执行 `npm run build` 构建通过，且已完成本机 MySQL 8.1 实库全流程人工验证。

### 5.2 检索效果对比与响应时间实测（2026-12-27）

使用固定测试语料（3 篇 Markdown 文档 + 1 条同步知识条目，共 7 个 chunks）和 15 道带参考答案与预期来源的测试问题（见 `docs/experiments/test-questions.json`），在真实运行的 Spring Boot 与 Python Embedding 服务上开展对比实验（详细逐题数据见 `docs/experiments/experiment-report.md`）：

| 对比维度 | 关键词检索（2-gram 词频） | 向量检索（64 维 Hashing 余弦） |
| --- | --- | --- |
| 库内 13 题 Hit@1（首位命中） | **10 / 13 (76.9%)** | 8 / 13 (61.5%) |
| 库内 13 题 Hit@3（前 3 命中） | **13 / 13 (100.0%)** | **13 / 13 (100.0%)** |
| A 类原词匹配 Hit@1（6 题） | 5 / 6 (83.3%) | **6 / 6 (100.0%)** |
| B 类近义口语改写 Hit@1（5 题） | **3 / 5 (60.0%)** | 1 / 5 (20.0%) |
| C 类知识条目同步 Hit@1（2 题） | **2 / 2 (100.0%)** | 1 / 2 (50.0%) |
| D 类库外无关问题（2 题） | 弱误召回 1 条（`score = 1`） | 误召回 3 条（`score ≈ 0.65`） |
| 平均响应时间（45 次实测） | **14.73 ms**（P95 `29.65 ms`） | 46.45 ms（P95 `65.39 ms`） |

**核心接口响应时间基准**：健康检查 `14.23 ms`、知识条目查询 `13.19 ms`、文档列表 `18.88 ms`、问答主链路（不含外部 LLM 网络耗时）`21.67 ms`、历史查询 `21.81 ms`、登录（含 PBKDF2 65536 次迭代）`197.35 ms`。

**实验分析结论**：
1. 关键词检索在库内问题上达到 76.9% 的 Hit@1 和 100% 的 Hit@3，且平均耗时仅 14.73 ms，适合作为当前系统的稳定主链路。
2. 调试版 64 维 Hashing 向量服务并非语义预训练模型，面对口语改写（B 类）和库外无关问题（D 类）容易产生哈希碰撞，且每次查询需对全部 chunks 实时请求 Python 服务，耗时约为关键词检索的 3.15 倍。
3. 针对库外无关问题中因通用词（「需要」）导致的 `score = 1` 弱命中，后续可通过停用词过滤与最低分数阈值进一步收敛。

## 6. 系统不足与后续展望

### 6.1 当前不足

1. **文档格式有限**：当前支持 TXT 和 Markdown，尚未支持 PDF、Word 文档解析。
2. **向量表示与索引方式仍为实验版**：当前 Python 服务使用 64 维 Hashing 向量且查询时逐片实时计算，尚不具备真实中文语义 Embedding 模型的泛化能力与大规模索引效率。
3. **关键词排序策略较轻量**：未引入 BM25 权重、停用词表和最低相关性阈值。
4. **交互模式以单轮问答为主**：暂未实现流式输出（SSE）与多轮上下文对话记忆。

### 6.2 后续展望

1. 接入 PDFBox / Apache POI 扩展 PDF 与 Word 文本解析能力。
2. 将 Python 调试版 Hashing 向量替换为真实中文语义 Embedding 模型，并在文档/条目入库时预计算持久化向量。
3. 在关键词检索中增加停用词过滤与得分阈值，结合向量检索构建混合检索与重排策略。
4. 引入 SSE 流式响应与 Docker Compose 一键编排部署，提升用户体验与运维效率。
