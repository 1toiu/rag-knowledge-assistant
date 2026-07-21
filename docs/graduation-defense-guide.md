# 毕业设计答辩说明

## 一句话介绍

这是一个基于 Spring Boot 和 Vue 的知识库问答系统，支持文档上传、文本切分、知识检索、大模型问答、引用来源展示和问答历史管理。

## 系统边界

- 智能问答主链路使用轻量关键词检索，重点是完整实现知识库问答系统。
- Python hashing embedding 用于向量检索对比实验，不描述为训练模型或生产级向量数据库。
- 本地默认使用 H2，项目同时提供 MySQL 配置，用于说明不同环境的数据库切换。
- 系统不包含用户权限、多租户和复杂算法优化，避免偏离毕业设计主线。

## 系统架构

```mermaid
flowchart LR
    U["用户"] --> V["Vue 工作台"]
    V --> B["Spring Boot 后端"]
    B --> D["H2 / MySQL"]
    B --> L["DeepSeek API"]
    B -. "向量检索调试" .-> P["Python Embedding 服务"]
```

## 核心流程

```mermaid
flowchart TD
    A["上传 TXT / Markdown"] --> B["格式、大小、同名校验"]
    B --> C["UTF-8 文本解析"]
    C --> D["500 字符切分 + 80 字符 overlap"]
    D --> E["保存文档与 chunks"]
    E --> F["用户提问"]
    F --> G["关键词检索 Top-K chunks"]
    G --> H["拼接上下文并调用 DeepSeek"]
    H --> I["返回回答与引用来源"]
    I --> J["保存问答及引用快照"]
```

## 数据库关系

```mermaid
erDiagram
    DOCUMENTS ||--o{ DOCUMENT_CHUNKS : contains
    CHAT_HISTORY ||--o{ CHAT_HISTORY_CITATIONS : records

    DOCUMENTS {
        varchar id PK
        varchar file_name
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
        varchar history_id FK
        int citation_order
        varchar file_name
        int chunk_index
        int score
        text preview
    }
```

历史引用表保存的是回答生成时的来源快照，因此不直接关联 documents 外键。即使后来删除原文档，历史回答仍然可以展示当时的依据。

## 现场演示顺序

1. 打开系统，展示后端在线状态。
2. 上传 `docs/demo-knowledge-base.md`。
3. 打开文档详情，展示 chunk 内容、字符数和位置范围。
4. 使用“只检索”查看关键词命中的 Top-K 片段。
5. 使用“发送”展示 DeepSeek 回答与引用来源。
6. 打开问答历史，恢复刚才的回答与引用。
7. 可选展示向量检索，明确它是对比实验功能。

## 常见答辩问题

### 为什么要切分文档？

长文档直接交给模型成本高且检索范围不准确。切成 chunks 后，只需要召回与问题相关的片段。

### 为什么需要 overlap？

overlap 可以保留相邻片段之间的上下文，避免一句完整的话刚好在切分边界处断开。

### 如何减少模型幻觉？

系统先检索知识库，再要求模型基于检索上下文回答，并在页面展示引用来源。这样可以检查回答是否有文档依据。

### 为什么主链路使用关键词检索？

关键词检索实现简单、结果可解释、演示稳定，符合本项目以系统设计与实现为主的定位。向量检索作为扩展实验，用来比较不同召回方式。

### 为什么历史引用不直接关联文档表？

历史引用属于回答生成时的快照。文档被删除后，历史记录仍应保留当时的文件名和引用片段，所以只对 chat_history 设置级联关系。

## 测试说明

后端自动化测试覆盖健康检查、文档上传、格式校验、同名校验、文本切分、列表查询、级联删除、关键词检索、向量检索调试、问答引用和历史引用恢复。当前共 14 个测试，全部通过；前端生产构建也已通过。
