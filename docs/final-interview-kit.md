# RAG 知识库项目最终面试材料包

## 1. 项目一句话

这是一个基于 Spring Boot + Vue + DeepSeek + Python embedding 服务的本地知识库 RAG 问答系统，支持文档上传、chunk 切分、MySQL 持久化、关键词检索、向量检索调试、大模型回答和引用来源展示。

## 2. 简历项目名称

```text
基于 Spring Boot + Vue + DeepSeek 的 RAG 知识库问答系统
```

如果想突出岗位里的 Python / AI 集成，可以写：

```text
基于 Spring Boot + Vue + Python Embedding 服务的 RAG 知识库问答系统
```

## 3. 简历描述

```text
基于 Spring Boot + Vue 构建 RAG 知识库问答系统，支持 TXT/Markdown 文档上传、文本解析、chunk 切分、MySQL/H2 持久化、关键词检索、Python embedding 向量检索调试、DeepSeek 大模型问答和引用来源展示。项目通过检索调试接口对比关键词检索与向量检索结果，支持定位 RAG 回答不准时的检索问题，并整理 Cloudflare Tunnel 演示部署与 Linux + Nginx 生产式部署方案。
```

## 4. 简历 bullet

- 使用 Vue 3 构建知识库问答工作台，支持文档上传、文档管理、智能问答、关键词检索调试、向量检索调试和引用来源展示。
- 使用 Spring Boot 设计 RESTful API，封装统一响应、参数校验、全局异常处理、CORS 配置和 Actuator 健康检查。
- 对接 DeepSeek Chat Completions API，通过环境变量管理 API Key、模型名和 Base URL，避免敏感信息硬编码。
- 实现 TXT/Markdown 文档解析与 chunk 切分，使用 overlap 保留上下文连续性，并将 documents 和 document_chunks 持久化到 MySQL/H2。
- 新增 Python embedding 服务，Spring Boot 通过 HTTP 调用该服务生成文本向量，实现业务服务与模型服务解耦。
- 实现关键词检索和 embedding 相似度检索调试接口，支持对比 Top-K 命中 chunks，用于分析 RAG 回答质量。
- 设计 citations 结构化引用来源，返回文件名、chunk 编号、匹配分数和内容预览，提升回答可溯源性。
- 整理 Cloudflare Tunnel 演示部署和 Linux + Nginx + MySQL 生产式部署方案，说明前端、后端、模型服务和数据库的部署关系。

## 5. 3 分钟项目介绍

可以这样讲：

```text
我做了一个 RAG 知识库问答系统，用来解决大模型无法直接回答本地私有文档内容的问题。

用户可以在前端上传 TXT 或 Markdown 文档，后端会解析文本，把长文档切分成 chunks，并保存到数据库里。用户提问时，后端先从 chunks 中检索相关片段，再把这些片段作为上下文传给 DeepSeek，让模型基于知识库内容生成回答，并在页面展示引用来源。

项目后端使用 Spring Boot，提供文档上传、文档列表、删除、chunk 查询、聊天问答、检索调试和向量检索调试接口。数据库支持 H2 和 MySQL 两套配置，本地快速开发用 H2，贴近部署环境时切到 MySQL。

为了贴近 AI 应用开发场景，我还单独做了一个 Python embedding 服务。Spring Boot 通过 HTTP 调用它，把问题和 chunks 转成向量，并计算余弦相似度。前端可以同时查看关键词检索和向量检索结果，用来判断 RAG 回答不准到底是检索问题、embedding 问题，还是模型回答问题。

部署方面，我整理了两种方案：个人演示可以用 Cloudflare Tunnel 把本地服务暴露到公网；生产式部署则可以把前端 dist、Spring Boot、Python embedding 服务和 MySQL 放到 Linux 服务器，由 Nginx 托管前端并反向代理 /api 到后端。
```

## 6. 演示流程

面试展示时按这个顺序，别一上来讲太多技术细节：

```text
1. 打开前端页面。
2. 展示后端在线状态。
3. 上传一份 Markdown 文档。
4. 展示文档列表、字符数和 chunk 数。
5. 打开文档详情，展示后端真实返回的 chunks 和切分位置。
6. 点击“只检索”，展示关键词命中的 chunks。
7. 点击“向量检索”，展示 embedding 相似度检索结果。
8. 点击“发送”，展示 DeepSeek 回答。
9. 展示引用来源和问答历史，说明回答依据可以恢复和追溯。
10. 打开 MySQL / DBeaver，展示 documents、document_chunks、chat_history 和 chat_history_citations。
11. 简单说明部署方案：Cloudflare Tunnel 演示，Linux + Nginx 生产式部署。
```

## 7. 架构讲法

```text
前端 Vue 负责页面交互：文档上传、问题输入、结果展示。

Spring Boot 负责业务 API：文档管理、RAG 问答、检索调试、统一异常和日志。

MySQL 负责持久化：documents 表保存文档元信息和原文，document_chunks 表保存切分后的 chunks。

Python embedding 服务负责文本向量化，Spring Boot 通过 HTTP 调用它。

DeepSeek 负责大模型回答，后端把检索到的 chunks 拼接进 prompt 后再调用模型。
```

## 8. 核心流程

```text
文档上传
-> 文本解析
-> chunk 切分
-> 保存文档和 chunks
-> 用户提问
-> 检索相关 chunks
-> 拼接 prompt
-> 调用 DeepSeek
-> 返回回答和 citations
```

向量检索调试流程：

```text
用户提问
-> Spring Boot 调 Python 生成 question embedding
-> 遍历 chunks，生成 chunk embedding
-> 计算余弦相似度
-> 返回 Top-K chunks
```

## 9. 面试常见问题

**Q1：什么是 RAG？**

RAG 是 Retrieval-Augmented Generation，检索增强生成。简单说，就是先从知识库里检索和问题相关的内容，再把这些内容作为上下文交给大模型回答。这样可以让模型回答私有文档内容，并减少幻觉。

**Q2：为什么要切 chunk？**

长文档直接传给模型成本高、容易超出上下文限制，而且检索不精确。切成 chunks 后，可以只召回和问题相关的小片段。

**Q3：为什么要 overlap？**

为了避免一句话或一个知识点刚好被切在两个 chunk 边界，overlap 可以保留相邻 chunk 的上下文连续性。

**Q4：为什么先做关键词检索？**

关键词检索实现简单、稳定，适合先跑通 RAG 主流程。后续再引入 embedding 向量检索做语义召回。

**Q5：向量检索怎么做？**

把问题和 chunks 转成 embedding 向量，然后用余弦相似度计算相关性，按 score 排序返回 Top-K chunks。

**Q6：为什么 Python embedding 服务要独立出来？**

因为 Java 后端更适合业务 API、数据库和日志，Python 更适合模型推理和算法实验。拆开后，模型服务可以独立升级，后续可以替换成 PyTorch 或 sentence-transformers。

**Q7：为什么现在的 embedding 不是直接用真实模型？**

当前版本先用 hashing embedding 跑通链路，重点是验证 Java 调 Python、向量生成、相似度计算和前端展示。后续可以替换真实 embedding 模型，接口格式保持不变。

**Q8：怎么排查 RAG 回答不准？**

先看检索结果。如果“只检索”和“向量检索”都没命中相关 chunks，问题在检索或文档内容；如果检索命中了但回答不好，问题可能在 prompt、模型参数或模型能力。

**Q9：为什么要 citations？**

citations 可以展示回答依据来自哪个文件、哪个 chunk，提升可溯源性，也方便排查模型有没有基于知识库回答。

**Q10：MySQL 和 H2 怎么选择？**

H2 适合本地快速开发和测试，MySQL 更接近真实部署环境。项目通过 Spring Profile 切换数据库，业务代码不用改。

**Q11：删除文档时 chunks 怎么处理？**

document_chunks 表通过 document_id 外键关联 documents 表，并设置 ON DELETE CASCADE。删除文档时，对应 chunks 会自动删除，避免孤儿数据。

**Q12：部署怎么做？**

个人演示可以用 Cloudflare Tunnel 把本地前端和后端暴露到公网。生产式部署一般是 Linux + Nginx，Nginx 托管前端 dist，并反向代理 /api 到 Spring Boot，Spring Boot 内部调用 Python embedding 服务和 MySQL。

## 10. 岗位匹配说法

这个岗位要求 AI 应用系统设计开发、模型接口调用、RESTful API、Python、MySQL、Linux/Nginx 部署理解。这个项目的对应关系是：

```text
AI 应用开发：RAG 知识库问答系统
模型接口调用：DeepSeek API + Python embedding 服务
Python：独立 embedding 服务
MySQL：documents / document_chunks 持久化
RESTful API：文档、检索、聊天、embedding debug 接口
前端交互：Vue 工作台
部署理解：Cloudflare Tunnel 演示 + Linux/Nginx 方案
模型效果验证：关键词检索 vs 向量检索对比面板
```

## 11. 不要夸大的地方

面试时不要说：

```text
我做了生产级向量数据库。
我有完整生产环境部署经验。
我训练了大模型。
```

更稳的说法：

```text
我完成了 RAG 应用主链路和向量检索调试链路。
我做过 Cloudflare Tunnel 公网演示，也理解 Linux + Nginx 的生产式部署方式。
当前 embedding 是调试版，后续可以替换成真实模型。
```

## 12. 后续可以迭代但非必须

这些可以作为“后续优化方向”，不用现在都做：

- 上传时预计算并持久化 chunk embedding。
- 接入真实 embedding 模型。
- 使用向量数据库。
- 支持 PDF 解析。
- 为问答历史增加分页和按关键词筛选。
- 增加用户权限。
- 使用 Docker Compose 部署。

## 13. 最终项目成熟度判断

当前项目已经适合作为简历项目展示。

原因：

- 有完整前后端交互。
- 有真实大模型 API 调用。
- 有文档解析、chunk、检索、回答、引用来源。
- 有 MySQL 持久化。
- 有 Python embedding 服务。
- 有关键词检索和向量检索对比。
- 有日志排查和部署讲法。

它不是生产级商业系统，但已经足够证明你具备 AI 应用开发的基础能力和项目落地意识。
