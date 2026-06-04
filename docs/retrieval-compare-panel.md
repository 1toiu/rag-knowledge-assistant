# 第 19 次开发：前端关键词检索与向量检索对比面板

## 本次目标

把后端的向量检索调试接口接到 Vue 前端，让页面同时支持：

- 只检索：调用关键词检索 `/api/retrieval/debug`
- 向量检索：调用 embedding 相似度检索 `/api/retrieval/vector-debug`
- 发送：调用大模型问答 `/api/chat`

这样面试演示时，不需要只看 PowerShell JSON，可以直接在页面上展示检索结果。

## 为什么要做对比面板

RAG 回答质量很大程度取决于“检索阶段有没有找对 chunks”。

关键词检索和向量检索的关注点不同：

- 关键词检索：看字面匹配，简单稳定，容易解释。
- 向量检索：看语义相似度，更贴近真实 RAG，但依赖 embedding 效果。

把两种检索都展示出来，可以用来对比模型效果，符合目标岗位里“模型效果验证与应用优化”的要求。

## 前端新增交互

问题输入框旁边现在有三个操作：

- 只检索
- 向量检索
- 发送

点击“向量检索”后，前端会请求：

```text
POST /api/retrieval/vector-debug
```

并把返回的 matches 展示到引用来源区域。

## 页面展示内容

向量检索完成后，会展示：

- 当前检索模式：向量检索。
- 扫描 chunk 数。
- embedding 维度。
- 命中的文件名。
- chunk 编号。
- score。
- chunk 内容预览。

其中 score 是余弦相似度，越接近 1 表示越相似。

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

再启动前端：

```powershell
cd D:\AI_Project\frontend
npm run build
cd dist
python -m http.server 8088 --bind 127.0.0.1
```

打开：

```text
http://127.0.0.1:8088/
```

测试顺序：

1. 上传一个文档。
2. 输入一个和文档相关的问题。
3. 点击“只检索”，看关键词命中的 chunks。
4. 点击“向量检索”，看向量检索命中的 chunks。
5. 对比两种结果是否一致。
6. 再点击“发送”，让大模型基于检索上下文回答。

## 面试怎么讲

可以这样说：

我在前端增加了关键词检索和向量检索的对比入口。这样当 RAG 回答不准确时，可以先不调用大模型，而是分别查看关键词检索和向量检索命中了哪些 chunks。

如果关键词检索没命中，但向量检索命中了，说明语义检索更适合这个问题。如果两者都没命中，可能是文档内容不足、chunk 切分不合理，或者 embedding 模型效果不够好。

这个功能主要用于模型效果验证和调试，不只是展示最终答案。

## 当前限制

当前向量检索每次都会实时计算所有 chunk embedding，文档多时会慢。

后续应该在上传文档时提前生成 chunk embedding，并持久化到数据库或向量数据库。

## 下一步建议

下一步做 embedding 持久化：

```text
上传文档
-> 切分 chunks
-> 调 Python 生成 chunk embedding
-> 保存到 MySQL
-> 提问时只生成 question embedding
-> 和已保存的 chunk embedding 计算相似度
```
