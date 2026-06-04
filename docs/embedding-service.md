# 第 17 次开发：Python Embedding 服务与 Java 后端集成

## 本次目标

根据目标岗位中的 Python、AI 应用开发、模型接口调用要求，新增一个独立的 Python embedding 服务，并让 Spring Boot 通过 HTTP 调用它。

这一步先不追求真实深度学习模型，而是先跑通跨服务调用链路：

```text
Vue / Postman / 浏览器
-> Spring Boot
-> Python embedding service
-> 返回文本向量
```

## 为什么先做独立 Python 服务

AI 项目里，业务系统和模型服务经常是分开的：

- Java / Spring Boot 负责业务 API、权限、数据库、日志。
- Python 负责模型推理、embedding、算法实验。

这样做的好处是：

- Java 后端不用直接依赖 PyTorch。
- Python 模型可以独立升级。
- 后续可以把简单 embedding 换成真实模型。
- 部署时可以把模型服务单独扩容。

## 当前 Python 服务能力

目录：

```text
embedding-service/app.py
```

当前服务不依赖第三方库，使用 Python 标准库启动 HTTP 服务。

接口：

```text
GET /health
POST /embed
```

`/embed` 请求：

```json
{
  "text": "RAG 的核心流程是什么？"
}
```

响应：

```json
{
  "success": true,
  "textLength": 13,
  "dimension": 64,
  "embedding": []
}
```

当前 embedding 算法是简单的字符/2-gram hashing，不是生产级模型。它的价值是先让你学会“文本变向量”和“Java 调 Python 服务”。

## 启动 Python 服务

```powershell
cd D:\AI_Project\embedding-service
python app.py
```

默认端口：

```text
http://127.0.0.1:8001
```

健康检查：

```text
http://127.0.0.1:8001/health
```

## Spring Boot 调试接口

新增接口：

```text
POST /api/embeddings/debug
Content-Type: application/json
```

请求：

```json
{
  "text": "RAG 检索"
}
```

返回：

```json
{
  "success": true,
  "data": {
    "textLength": 6,
    "dimension": 64,
    "embedding": [],
    "preview": []
  }
}
```

`preview` 只展示前 8 个向量值，方便调试时快速查看。

## 配置项

Spring Boot 配置：

```yaml
app:
  embedding:
    base-url: ${EMBEDDING_BASE_URL:http://127.0.0.1:8001}
    timeout: ${EMBEDDING_TIMEOUT:10s}
```

如果 Python 服务不在本机，可以设置：

```powershell
$env:EMBEDDING_BASE_URL="http://你的服务器地址:8001"
```

## 如何验证

1. 启动 Python 服务。
2. 浏览器访问：

```text
http://127.0.0.1:8001/health
```

3. 启动 Spring Boot。
4. 调用：

```text
POST http://127.0.0.1:8080/api/embeddings/debug
```

5. 如果返回 dimension 和 embedding，说明 Java 调 Python 成功。

## 日志怎么看

Spring Boot 日志里会看到：

```text
Embedding request started
Embedding request completed
```

如果 Python 服务没启动，后端会返回：

```text
Python embedding 服务调用失败，请确认 8001 端口服务已启动。
```

这个错误说明 Spring Boot 正常，但依赖的 Python 服务不可用。

## 面试怎么讲

可以这样说：

我把 embedding 能力拆成了独立 Python 服务，Spring Boot 通过 HTTP 调用它。这样业务系统和模型推理服务解耦，Java 后端负责 REST API、数据库和日志，Python 服务负责文本向量化。

当前版本为了先跑通链路，使用了简单的 hashing embedding。后续可以替换成 sentence-transformers 或 PyTorch 模型，而 Spring Boot 侧只要保持 `/embed` 接口格式不变，业务代码不需要大改。

## 和岗位要求的对应关系

- Python：新增独立 Python 服务。
- AI 应用开发：实现文本向量化服务。
- 模型接口调用：Spring Boot 通过 HTTP 调用 Python 模型服务。
- 系统架构：业务服务和模型服务解耦。
- 模型效果优化：下一步可以用真实 embedding 替换 hashing，并对比检索命中率。

## 下一步建议

下一步把当前关键词检索升级为 embedding 相似度检索。

可以先做内存版向量检索：

```text
上传文档
-> chunk 切分
-> 调 Python 服务生成 chunk embedding
-> 用户提问
-> 调 Python 服务生成 question embedding
-> 计算余弦相似度
-> 返回 Top-K chunks
```
