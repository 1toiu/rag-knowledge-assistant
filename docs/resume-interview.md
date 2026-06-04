# 简历与面试讲法

## 项目名称

基于 Spring Boot + Vue + DeepSeek 的本地知识库 RAG 问答系统

## 简历描述

```text
基于 Spring Boot + Vue + DeepSeek 构建本地知识库 RAG 问答系统，支持 TXT/Markdown 文档上传、文本解析、chunk 切分、H2 持久化、关键词检索、上下文增强生成和引用来源展示。
```

## 简历要点

- 使用 Vue 3 构建知识库问答工作台，支持文档上传、模型选择、后端状态检测、智能问答、检索调试和引用来源展示。
- 使用 Spring Boot 设计后端 REST API，封装统一响应、参数校验、全局异常处理和 CORS 配置。
- 对接 DeepSeek Chat Completions API，通过环境变量读取 API Key、Base URL 和模型名，避免敏感信息硬编码。
- 实现 TXT/Markdown 文档上传与 UTF-8 文本解析，按固定字符长度和 overlap 切分 chunk。
- 使用 H2 + JdbcTemplate 持久化 documents 和 document_chunks，避免后端重启后文档丢失。
- 实现文档列表和删除接口，删除文档时通过数据库外键级联删除对应 chunks。
- 实现关键词检索版 RAG，从文档 chunks 中召回 Top-K 相关片段，并将上下文拼接进 prompt 生成回答。
- 设计结构化 citations，返回文件名、chunk 编号、匹配分数和片段预览，提升回答可溯源性。
- 增加检索调试接口，支持不调用大模型直接查看命中 chunks，用于定位检索问题和节省 API 额度。

## 面试讲项目背景

这个项目解决的是通用大模型无法直接回答私有文档内容的问题。用户先上传本地知识库文档，系统把文档解析成纯文本并切分成 chunks，然后保存到 H2 数据库。用户提问时，后端先从 chunks 中检索相关片段，再把这些片段作为上下文传给 DeepSeek，最后返回基于上下文的回答和引用来源。

## 面试讲技术架构

前端使用 Vue 负责页面交互，包括文档上传、问题输入、模型选择、检索调试和引用来源展示。

后端使用 Spring Boot 提供 REST API，包括健康检查、文档上传、chunk 查询、聊天问答和检索调试。

大模型调用封装在独立的 `DeepSeekClient` 中，业务层只关心返回的回答，方便后续替换其他模型供应商。

文档和 chunks 使用 H2 + JdbcTemplate 存储。H2 适合本地学习和演示，后续可以迁移到 MySQL、PostgreSQL 或向量数据库。

文档管理接口包括上传、列表查询、chunk 查询和删除。删除文档时，数据库通过外键 `ON DELETE CASCADE` 删除对应 chunks，避免留下脏数据。

## 面试讲 RAG 流程

```text
文档上传
-> 文本解析
-> chunk 切分
-> 写入数据库
-> 用户提问
-> 检索相关 chunk
-> 拼接上下文 prompt
-> 调用 DeepSeek
-> 返回回答和引用来源
```

## 面试讲 API Key 安全

API Key 没有写死在代码里，而是通过环境变量读取：

```powershell
$env:DEEPSEEK_API_KEY="..."
```

后端配置通过 `application.yml` 读取：

```yaml
app:
  llm:
    api-key: ${DEEPSEEK_API_KEY:}
```

这样可以避免密钥泄露，也方便不同环境配置不同模型服务。

## 面试讲数据库设计

我没有一开始就上复杂的向量数据库，而是先用 H2 + JdbcTemplate 把文档和 chunk 持久化下来。

主要有两张表：

- `documents`：保存文档 id、文件名、后缀、大小、字符数、原始文本和上传时间。
- `document_chunks`：保存 chunk id、document_id、chunk 编号、起止 offset、字符数和 chunk 内容。

这样做的好处是：后端重启后文档不会丢失，并且后续替换成 MySQL 或向量数据库时，业务流程不用推倒重写。

## 面试讲日志排查

我会先看后端日志判断问题属于哪一层。

如果看到：

```text
Document parsed
```

说明文档上传和解析成功。

如果看到：

```text
Keyword retrieval completed: matchedChunks=0
```

说明没有检索到上下文，应该优化检索或换问题。

如果看到：

```text
LLM request started
LLM request completed
```

说明 DeepSeek API 调用成功。

如果大模型调用失败，我会根据 HTTP 状态码判断：

```text
401：API Key 问题
402：余额或额度问题
400：请求参数问题
timeout：网络或 Base URL 问题
```

## 面试讲为什么要有检索调试

RAG 回答不准时，不一定是模型问题，也可能是检索没有命中正确 chunk。

所以我加了检索调试接口：只检索，不调用 DeepSeek。这样可以先看命中的 chunks 是否和问题相关。如果检索结果不相关，就优化检索；如果检索结果相关但回答不好，再优化 prompt 或模型参数。

## 当前不足

当前版本还不是最终生产系统，主要限制有：

- 当前数据库是本地 H2，适合学习和演示，不适合作为生产数据库。
- 当前检索是关键词检索，还不是 embedding 向量检索。
- 暂时只支持 TXT 和 Markdown，还没有支持 PDF。
- 还没有用户权限、文档删除、历史会话和部署配置。

这些不足也是后续迭代方向。

## 面试可能被问到的问题

**为什么要切分 chunk？**

长文档直接传给模型成本高、上下文容易超限，而且检索不精确。切成 chunk 后，可以只召回和问题相关的小片段。

**为什么要 overlap？**

避免重要句子刚好被切在两个 chunk 边界，保留相邻片段之间的上下文连续性。

**为什么先做关键词检索？**

关键词检索实现简单，可以先跑通 RAG 主流程。后续可以把 `RetrievalService` 替换成 embedding + 向量数据库。

**为什么用 H2？**

H2 配置简单、启动快，适合本地学习和演示。这个阶段重点是先理解“数据持久化”和“RAG 链路”，后续可以迁移到 MySQL 或 PostgreSQL。

**删除文档时为什么 chunks 也会删除？**

因为 `document_chunks.document_id` 外键关联 `documents.id`，并配置了 `ON DELETE CASCADE`。删除主表文档时，数据库会自动删除从表 chunks，避免出现找不到文档的孤儿 chunk。

**怎么判断回答是否基于知识库？**

看 citations。如果回答下方有命中的文件、chunk 编号和预览片段，就说明模型回答时有检索上下文。

**如果回答不准确怎么排查？**

先用“只检索”功能看命中的 chunks。如果检索结果不相关，问题在检索；如果检索结果相关但回答不好，问题可能在 prompt 或模型参数。

**为什么 API Key 不能写代码里？**

API Key 泄露会导致别人使用你的额度，造成费用风险。应该通过环境变量或配置中心管理。
