# Python Embedding Service

这是一个用于学习和面试展示的 Python 向量化服务。

当前版本不依赖第三方库，使用简单的字符/2-gram hashing 生成固定长度向量。它不是生产级 embedding 模型，作用是先跑通：

```text
Spring Boot
-> HTTP 调用 Python 服务
-> Python 返回文本向量
-> 后端用于调试和后续向量检索
```

## 启动

```powershell
cd D:\AI_Project\embedding-service
python app.py
```

服务地址：

```text
http://127.0.0.1:8001
```

## 健康检查

```text
GET http://127.0.0.1:8001/health
```

## 生成向量

```text
POST http://127.0.0.1:8001/embed
Content-Type: application/json
```

请求：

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
  "embedding": [0.0, 0.1]
}
```

## 面试讲法

可以这样说：

我把向量化能力拆成独立 Python 服务，Java 后端通过 HTTP 调用它。这样做的好处是后端业务系统和模型推理服务解耦，后续可以把当前的简单 hashing embedding 替换成 sentence-transformers、PyTorch 或其他真实 embedding 模型。
