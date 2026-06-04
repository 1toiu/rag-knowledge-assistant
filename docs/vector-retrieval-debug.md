# 第 18 次开发：Embedding 相似度检索调试接口

## 本次目标

在已有 Python embedding 服务基础上，新增向量检索调试接口：

```text
POST /api/retrieval/vector-debug
```

它会把用户问题和数据库里的 chunks 都转成向量，然后计算余弦相似度，返回 Top-K 相关 chunks。

## 为什么先做 vector-debug

当前项目的正式聊天链路仍然使用关键词检索，这是为了保持主流程稳定。

向量检索先做成 debug 接口，是为了单独验证：

- Spring Boot 能不能调用 Python embedding 服务。
- question embedding 是否能生成。
- chunk embedding 是否能生成。
- 余弦相似度计算是否正常。
- 向量检索结果和关键词检索有什么差异。

这样即使向量检索效果还不稳定，也不会影响原来的 RAG 问答链路。

## 接口说明

请求：

```text
POST http://127.0.0.1:8080/api/retrieval/vector-debug
Content-Type: application/json
```

请求体：

```json
{
  "question": "权限控制怎么实现？",
  "topK": 3
}
```

返回字段：

- question：原始问题。
- topK：返回数量。
- matchedCount：实际返回 chunks 数。
- scannedChunkCount：扫描了多少个 chunks。
- dimension：embedding 向量维度。
- matches：按相似度排序后的 chunks。

## 向量检索流程

```text
用户问题
-> 调 Python /embed 生成 question embedding
-> 遍历数据库中的 documents 和 chunks
-> 每个 chunk 调 Python /embed 生成 chunk embedding
-> 计算 question 和 chunk 的余弦相似度
-> 按 score 从高到低排序
-> 返回 Top-K chunks
```

## 什么是余弦相似度

余弦相似度用来衡量两个向量方向是否接近。

简单理解：

- 越接近 1，越相似。
- 越接近 0，越不相关。

公式可以简单理解为：

```text
cosine = dot(a, b) / (|a| * |b|)
```

其中：

- dot(a, b)：两个向量对应位置相乘再求和。
- |a|、|b|：向量长度。

## 当前实现的限制

当前版本为了学习和调试，每次请求都会临时计算所有 chunk embedding。

这不适合生产环境，因为文档多了以后会很慢。

后续应该优化为：

```text
上传文档时生成 chunk embedding
-> 把 embedding 存入数据库或向量库
-> 用户提问时只生成 question embedding
-> 直接做向量相似度搜索
```

## 如何验证

先启动 Python embedding 服务：

```powershell
cd D:\AI_Project\embedding-service
python app.py
```

再启动 Spring Boot：

```powershell
cd D:\AI_Project\backend
mvn spring-boot:run
```

PowerShell 调用：

```powershell
Invoke-RestMethod `
  -Uri "http://127.0.0.1:8080/api/retrieval/vector-debug" `
  -Method Post `
  -ContentType "application/json" `
  -Body '{"question":"权限控制怎么实现？","topK":3}' |
ConvertTo-Json -Depth 6
```

## 面试怎么讲

可以这样说：

我在关键词检索之外新增了一个向量检索调试接口。它会调用 Python embedding 服务，把用户问题和文档 chunks 转成向量，然后用余弦相似度计算相关性，返回 Top-K chunks。

我没有一开始就直接替换正式 RAG 链路，而是先做成 debug 接口。这样可以对比关键词检索和向量检索的命中结果，也方便排查 embedding 服务、相似度计算和检索效果问题。

当前版本每次请求会临时计算 chunk embedding，适合学习和验证。后续会在上传文档时预先生成 chunk embedding，并存入 MySQL 或向量数据库，提高检索性能。

## 和岗位要求的对应关系

- Python：向量由 Python embedding 服务生成。
- AI 应用开发：实现从文本到向量再到检索的 AI 链路。
- 模型接口调用：Spring Boot 调用 Python 服务。
- 模型效果验证：可以对比关键词检索和向量检索结果。
- 系统架构：业务服务、模型服务、数据库分层。
