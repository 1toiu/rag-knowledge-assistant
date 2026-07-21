# 知识库问答系统毕业设计核心材料

本文档根据当前项目实际代码整理，可用于毕业论文的需求分析、系统设计、系统实现、系统测试和总结展望等章节。项目题目建议使用：**基于 Spring Boot 的知识库问答系统设计与实现**。

## 1. 需求分析与功能模块

### 1.1 项目目标

传统大语言模型无法直接获取用户本地文档中的最新或私有知识。为了让用户能够围绕自己的文档进行检索和问答，本系统设计并实现文档管理、文本切分、知识检索、大模型问答、引用来源展示和问答历史管理等功能。

系统以完整的信息系统实现为重点，不进行复杂算法优化。关键词检索作为智能问答的稳定主链路，向量检索作为扩展实验，用于比较不同检索方式并辅助分析回答质量。

### 1.2 用户角色

当前系统面向单一普通用户，不区分管理员和普通用户。用户可以上传和管理本地知识文档、查看文档切分结果、输入问题、调试检索结果、查看模型回答及引用来源，并管理问答历史。

### 1.3 功能需求

| 编号 | 功能名称 | 功能说明 |
| --- | --- | --- |
| F01 | 文档上传 | 上传 TXT、MD 或 Markdown 文档，单个文件不超过 5MB |
| F02 | 文件校验 | 校验空文件、扩展名、文件大小、文件名和同名文档 |
| F03 | 文本解析 | 使用 UTF-8 读取文档内容，并生成字符数和内容预览 |
| F04 | 文本切分 | 按固定长度切分文档，并使用 overlap 保留相邻片段上下文 |
| F05 | 文档管理 | 查询文档列表、查看 Chunk 详情和删除文档 |
| F06 | 关键词检索 | 根据用户问题召回 Top-K 相关知识片段 |
| F07 | 向量检索调试 | 调用 Python embedding 服务，计算余弦相似度并返回 Top-K 结果 |
| F08 | 智能问答 | 将检索片段拼接为上下文并调用 DeepSeek 生成回答 |
| F09 | 引用展示 | 展示回答依据的文件名、Chunk 编号、匹配分数和片段预览 |
| F10 | 问答历史 | 保存问题、回答、模型、时间和引用快照，支持查询与清空 |
| F11 | 状态检查 | 检查 Spring Boot 后端是否正常运行 |
| F12 | 工作台搜索 | 搜索系统页面、文档、检索记录和问答历史 |

### 1.4 非功能需求

| 类型 | 具体要求 |
| --- | --- |
| 易用性 | 页面提供清晰的上传、检索、发送、删除和查看详情入口 |
| 可靠性 | 对不合法文件和请求参数进行校验，异常通过统一响应返回 |
| 可维护性 | 前端、业务后端、模型接口和 embedding 服务分层组织 |
| 可扩展性 | H2 与 MySQL 可以通过 Spring Profile 切换，embedding 服务可独立替换 |
| 安全性 | DeepSeek API Key 通过环境变量注入，不写入前端和代码仓库 |
| 可追溯性 | 模型回答带有结构化引用，历史记录保存引用快照 |
| 兼容性 | 页面适配桌面端和窄屏，浏览器缩放时侧边栏不挤压主内容 |

### 1.5 功能模块图

```mermaid
flowchart TB
    S["知识库问答系统"]
    S --> D["文档管理模块"]
    S --> Q["智能问答模块"]
    S --> R["检索调试模块"]
    S --> H["历史记录模块"]
    S --> M["系统状态模块"]

    D --> D1["文档上传与校验"]
    D --> D2["文本解析与 Chunk 切分"]
    D --> D3["文档列表与详情"]
    D --> D4["文档删除"]

    Q --> Q1["问题与模型参数校验"]
    Q --> Q2["关键词召回 Top-K"]
    Q --> Q3["构造 Prompt"]
    Q --> Q4["调用 DeepSeek"]
    Q --> Q5["回答与引用展示"]

    R --> R1["关键词检索调试"]
    R --> R2["向量检索调试"]
    R --> R3["检索结果对比"]

    H --> H1["问答历史查询"]
    H --> H2["引用快照恢复"]
    H --> H3["历史清空"]

    M --> M1["后端健康检查"]
    M --> M2["模型与数据库配置展示"]
```

## 2. 数据库表结构说明

### 2.1 数据库设计

系统本地开发默认使用 H2 文件数据库，同时提供 MySQL 配置。业务代码通过 Spring `JdbcTemplate` 访问数据库，不依赖具体数据库实现。数据库包含 `documents`、`document_chunks`、`chat_history` 和 `chat_history_citations` 四张核心表。

```mermaid
erDiagram
    DOCUMENTS ||--o{ DOCUMENT_CHUNKS : contains
    CHAT_HISTORY ||--o{ CHAT_HISTORY_CITATIONS : records

    DOCUMENTS {
        varchar id PK
        varchar file_name
        varchar extension
        bigint size_bytes
        int char_count
        text content
        timestamp uploaded_at
    }

    DOCUMENT_CHUNKS {
        varchar id PK
        varchar document_id FK
        int chunk_index
        int start_offset
        int end_offset
        int char_count
        text content
    }

    CHAT_HISTORY {
        varchar id PK
        text question
        text answer
        varchar model
        int citation_count
        timestamp created_at
    }

    CHAT_HISTORY_CITATIONS {
        varchar history_id PK,FK
        int citation_order PK
        varchar document_id
        varchar chunk_id
        varchar file_name
        int chunk_index
        int score
        text preview
    }
```

### 2.2 documents 表

用于保存上传文档的元数据和原始文本。

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | VARCHAR(64) | 主键 | UUID 文档编号 |
| file_name | VARCHAR(512) | 非空 | 原始文件名 |
| extension | VARCHAR(32) | 非空 | 文件扩展名 |
| size_bytes | BIGINT | 非空 | 文件字节数 |
| char_count | INTEGER | 非空 | 文本字符数 |
| content | CLOB/LONGTEXT | 非空 | 文档原始文本 |
| uploaded_at | TIMESTAMP | 非空 | 上传时间 |

### 2.3 document_chunks 表

用于保存文档切分后的知识片段。`document_id` 关联 `documents.id`，并设置 `ON DELETE CASCADE`，因此删除文档时对应的 Chunks 会自动删除。

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | VARCHAR(64) | 主键 | UUID Chunk 编号 |
| document_id | VARCHAR(64) | 外键、非空 | 所属文档编号 |
| chunk_index | INTEGER | 非空 | Chunk 顺序，从 0 开始 |
| start_offset | INTEGER | 非空 | 在规范化文本中的起始位置 |
| end_offset | INTEGER | 非空 | 在规范化文本中的结束位置 |
| char_count | INTEGER | 非空 | Chunk 字符数 |
| content | CLOB/LONGTEXT | 非空 | Chunk 文本内容 |

### 2.4 chat_history 表

用于保存每次智能问答的主要信息。

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | VARCHAR(64) | 主键 | UUID 历史编号 |
| question | CLOB/LONGTEXT | 非空 | 用户问题 |
| answer | CLOB/LONGTEXT | 非空 | 模型回答 |
| model | VARCHAR(128) | 非空 | 使用的模型名称 |
| citation_count | INTEGER | 非空 | 引用数量 |
| created_at | TIMESTAMP | 非空 | 问答创建时间 |

### 2.5 chat_history_citations 表

用于保存回答生成时的引用快照。该表通过 `history_id` 关联 `chat_history.id` 并设置级联删除，但 `document_id` 和 `chunk_id` 不设置外键。这样即使用户后来删除原文档，历史回答仍能展示当时的引用依据。

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| history_id | VARCHAR(64) | 联合主键、外键 | 所属问答历史编号 |
| citation_order | INTEGER | 联合主键 | 引用顺序 |
| document_id | VARCHAR(64) | 非空 | 原文档编号快照 |
| chunk_id | VARCHAR(64) | 非空 | 原 Chunk 编号快照 |
| file_name | VARCHAR(512) | 非空 | 文件名快照 |
| chunk_index | INTEGER | 非空 | Chunk 顺序快照 |
| score | INTEGER | 非空 | 关键词匹配分数 |
| preview | CLOB/TEXT | 非空 | 引用内容预览 |

## 3. 核心接口设计

系统接口统一使用 `/api` 前缀，并通过 `ApiResponse` 返回成功状态、提示信息和业务数据。

| 请求方式 | 接口路径 | 主要作用 | 关键参数或返回值 |
| --- | --- | --- | --- |
| GET | `/api/health` | 检查后端状态 | 返回服务名称和 `UP` 状态 |
| POST | `/api/documents/upload` | 上传并解析文档 | `multipart/form-data`，字段名为 `file` |
| GET | `/api/documents` | 查询文档列表 | 返回文档元数据、预览和 Chunk 数量 |
| GET | `/api/documents/{documentId}/chunks` | 查询文档 Chunks | 返回内容、顺序、字符数和位置范围 |
| DELETE | `/api/documents/{documentId}` | 删除文档 | 文档 Chunks 通过外键级联删除 |
| POST | `/api/chat` | 执行知识库问答 | 问题、模型、temperature、maxTokens |
| GET | `/api/chat/history` | 查询最近问答历史 | `limit` 默认 20，最大按 50 处理 |
| DELETE | `/api/chat/history` | 清空问答历史 | 引用快照同步级联删除 |
| POST | `/api/retrieval/debug` | 调试关键词检索 | 问题和 Top-K，不调用大模型 |
| POST | `/api/retrieval/vector-debug` | 调试向量检索 | 问题和 Top-K，调用 Python 服务 |
| POST | `/api/embeddings/debug` | 调试文本向量生成 | 文本，返回 64 维向量及预览 |

### 3.1 智能问答请求示例

```json
{
  "question": "为什么切分文档时需要 overlap？",
  "model": "deepseek-v4-flash",
  "temperature": 0.3,
  "maxTokens": 512
}
```

后端会校验问题和模型不能为空，`temperature` 范围为 0 至 2，`maxTokens` 范围为 128 至 8192。

### 3.2 检索调试请求示例

```json
{
  "question": "文档删除后 Chunk 如何处理？",
  "topK": 5
}
```

`topK` 的有效范围为 1 至 10。检索调试接口只返回召回结果，不调用 DeepSeek，可以用于定位回答不准确是检索问题还是生成问题。

## 4. Chunk 切分与关键词检索实现

### 4.1 文本预处理

上传文件通过格式、大小、空内容和同名校验后，系统使用 UTF-8 读取文本，并执行以下规范化处理：

1. 将 Windows 换行符 `\r\n` 和单独的 `\r` 统一为 `\n`。
2. 将连续空格和制表符压缩为一个空格。
3. 删除文本首尾空白字符。

### 4.2 Chunk 切分规则

当前系统使用固定窗口切分：

- `chunkSize = 500`，每个 Chunk 最多 500 个字符。
- `overlap = 80`，相邻 Chunk 重叠 80 个字符。
- 第一个 Chunk 从位置 0 开始。
- 当前片段结束位置为 `min(start + 500, 文本长度)`。
- 若文本尚未结束，下一个起始位置为 `end - 80`。

例如，一篇长度为 1000 个字符的文档会按照以下范围切分：

```text
Chunk 0: [0, 500)
Chunk 1: [420, 920)
Chunk 2: [840, 1000)
```

使用 overlap 可以减少完整句子或知识点恰好位于切分边界时造成的语义丢失。

### 4.3 关键词检索流程

关键词检索主链路包括以下步骤：

1. 将问题转换为小写。
2. 使用正则表达式提取中文、英文和数字词项。
3. 忽略长度小于 2 的词项。
4. 对长度大于 2 的中文词项额外生成连续 2-gram。
5. 统计各词项在每个 Chunk 中出现的次数。
6. 只保留得分大于 0 的 Chunks。
7. 按得分降序排列，返回 Top-K 结果。

设问题得到的词项集合为 `T`，词项 `t` 在片段 `c` 中的出现次数为 `count(c,t)`，则当前匹配分数可以表示为：

```text
score(c, q) = Σ count(c, t),  t ∈ T
```

该方法计算简单、结果容易解释，适合作为毕业设计系统的稳定主链路。它不属于复杂算法优化。

### 4.4 智能问答流程

```mermaid
sequenceDiagram
    actor User as 用户
    participant Vue as Vue 前端
    participant Boot as Spring Boot
    participant DB as H2/MySQL
    participant LLM as DeepSeek

    User->>Vue: 输入问题并发送
    Vue->>Boot: POST /api/chat
    Boot->>DB: 查询文档和 Chunks
    Boot->>Boot: 关键词匹配并选择 Top-3
    Boot->>LLM: 问题 + 检索上下文
    LLM-->>Boot: 生成回答
    Boot->>DB: 保存问答和引用快照
    Boot-->>Vue: 回答、模型、citations
    Vue-->>User: 展示回答与引用来源
```

## 5. 系统测试用例与结果

### 5.1 测试环境

| 项目 | 配置 |
| --- | --- |
| 后端框架 | Spring Boot 3.3.5 |
| Java 版本 | Java 21 |
| 测试框架 | JUnit 5、Spring Boot Test、MockMvc、Mockito |
| 测试数据库 | H2 内存数据库 |
| 前端验证 | Vite 生产构建 |

### 5.2 自动化测试用例

| 编号 | 测试内容 | 预期结果 | 当前结果 |
| --- | --- | --- | --- |
| T01 | 无 API Key 时执行聊天 | 返回模拟回答且接口成功 | 通过 |
| T02 | 上传匹配文档后执行聊天 | 回答中包含文件名、Chunk 和分数引用 | 通过 |
| T03 | 查询和清空问答历史 | 可恢复引用快照并成功清空 | 通过 |
| T04 | 调试 embedding 接口 | 返回指定维度的向量数据 | 通过 |
| T05 | 上传 Markdown 文档 | 返回文档编号、字符数、预览和解析状态 | 通过 |
| T06 | 上传不支持的 PNG 文件 | 返回 400 错误和失败响应 | 通过 |
| T07 | 重复上传同名文件 | 返回 400 和同名文档提示 | 通过 |
| T08 | 上传长文本 | 文本被切分为多个 Chunks | 通过 |
| T09 | 查询文档列表 | 列表包含已上传文档 | 通过 |
| T10 | 删除文档 | 文档及对应 Chunks 被删除 | 通过 |
| T11 | 后端健康检查 | 返回成功和 `UP` 状态 | 通过 |
| T12 | 关键词检索调试 | 不调用 LLM 并返回匹配 Chunks | 通过 |
| T13 | 无空格中文问题检索 | 通过中文 2-gram 命中相关片段 | 通过 |
| T14 | 向量检索调试 | 返回维度、扫描数量、相似度和 Top-K | 通过 |

### 5.3 测试结论

当前后端共执行 14 项自动化测试，结果为：

```text
Tests run: 14
Failures: 0
Errors: 0
Skipped: 0
Result: BUILD SUCCESS
```

前端执行 `npm run build` 后可以正常生成生产文件，说明 Vue 模板、JavaScript 和 CSS 能够通过构建检查。自动化测试主要验证业务接口和核心服务，真实 DeepSeek 网络调用、不同浏览器显示效果和大量文档性能仍需通过人工测试补充。

### 5.4 建议保留的人工测试记录

| 编号 | 操作 | 观察内容 |
| --- | --- | --- |
| M01 | 上传固定演示文档 | 文档数、字符数和 Chunk 数正确更新 |
| M02 | 打开文档详情 | Chunk 内容、顺序、字符数和位置正确 |
| M03 | 点击“只检索” | 返回片段与问题相关，不产生模型费用 |
| M04 | 点击“发送” | 返回 DeepSeek 回答并显示引用来源 |
| M05 | 打开问答历史 | 能恢复刚才的回答和引用快照 |
| M06 | 调整浏览器宽度与缩放 | 导航、输入框和内容区域不横向溢出 |

## 6. 关键词检索与向量检索的简单对比

### 6.1 当前实现对比

| 对比项 | 关键词检索 | 向量检索调试 |
| --- | --- | --- |
| 当前定位 | 智能问答主链路 | 扩展实验和调试功能 |
| 输入处理 | 词项提取和中文 2-gram | 字符及 2-gram hashing embedding |
| 相关性计算 | 词项出现次数累加 | 64 维向量余弦相似度 |
| 外部依赖 | 无额外模型服务 | 依赖 Python embedding 服务 |
| 优点 | 简单、稳定、速度快、结果容易解释 | 可以比较文本整体特征，不要求词项完全一致 |
| 不足 | 同义词或表达差异较大时可能无法命中 | 当前不是语义模型，且每次查询会重新计算 Chunk 向量 |
| 答辩讲法 | 系统主要检索方式 | 用于验证向量检索链路和对比结果 |

### 6.2 向量检索计算方式

Python 服务将文本转换为 64 维 hashing 向量并进行 L2 归一化。Spring Boot 分别获取问题向量和 Chunk 向量，然后计算余弦相似度：

```text
cosine(q, c) = (q · c) / (||q|| × ||c||)
```

系统按照相似度从高到低返回 Top-K Chunks。当前实现会在每次查询时遍历全部 Chunks，并逐个请求 embedding，因此只适合小规模文档和功能验证。

### 6.3 对比实验建议

论文中可以使用同一份固定知识库和同一组问题，分别记录两种检索方式的首位命中文档、Top-K 结果和人工相关性判断。建议至少准备以下三类问题：

1. 包含文档原词的问题，用于验证关键词检索。
2. 使用近义表达的问题，用于观察两种方式的差异。
3. 与知识库无关的问题，用于观察无关召回情况。

在没有完成实际实验记录前，不应在论文中填写虚构的准确率、召回率或响应时间。

## 7. 系统不足与后续展望

### 7.1 当前不足

1. **文档格式有限。** 当前只支持 TXT 和 Markdown，尚未支持 PDF、Word 等常用格式。
2. **向量表示能力有限。** 当前 embedding 使用 hashing 方法，不具备真实预训练模型的语义理解能力。
3. **向量检索效率有限。** 系统每次查询都会重新计算全部 Chunk 向量，文档数量增加后响应时间会明显上升。
4. **检索策略较简单。** 关键词得分仅统计出现次数，没有使用 BM25、停用词、同义词或真实重排模型。
5. **缺少用户权限。** 当前是单用户本地系统，没有账号、角色和不同用户知识库隔离。
6. **缺少系统化效果评估。** 尚未建立标准问题集和人工标注结果，不能给出可靠的召回率等指标。
7. **部署自动化不足。** 已有部署说明，但尚未提供 Docker Compose 或统一的一键启动与健康检查脚本。
8. **前端地址配置固定。** 当前 API 地址为本机 `127.0.0.1:8080`，部署时需要改为环境变量。
9. **外部服务测试有限。** 自动化测试没有直接调用真实 DeepSeek，避免测试依赖网络和消耗 API 额度。

### 7.2 后续展望

后续可以在不改变系统总体结构的情况下逐步扩展：

1. 使用 PDFBox 等工具增加 PDF 文本解析，但需要明确暂不处理扫描版 PDF 的 OCR。
2. 将 hashing embedding 替换为真实中文 embedding 模型。
3. 在文档上传时预计算 Chunk 向量并持久化，避免查询时重复计算。
4. 使用向量数据库或支持向量字段的数据库完成近似相似度检索。
5. 建立固定测试集，对关键词检索和向量检索进行人工相关性评价。
6. 将前端 API 地址改为环境变量，并增加一键启动或 Docker Compose 部署。
7. 根据实际应用需要增加用户登录和知识库隔离，但不作为当前毕业设计的必做内容。

### 7.3 答辩总结建议

本系统已经完成从文档上传、文本切分、数据持久化、知识检索、大模型生成到引用追溯和历史管理的完整业务链路。系统重点在于知识库问答应用的设计与实现，而不是算法创新。关键词检索保证主流程稳定和可解释，向量检索调试展示了系统后续接入真实语义模型的扩展能力。
