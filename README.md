# 智库问答

[查看功能变更、验证结果和待办事项](CHANGELOG.md)

基于 Spring Boot + Vue + DeepSeek 的本地知识库 RAG 问答系统。

这个项目用于学习和展示大模型应用开发能力。系统支持上传 TXT/Markdown 文档，后端读取文本、切分 chunk，并使用 H2 + JdbcTemplate 持久化文档和 chunks。用户提问时，后端先检索相关 chunk，再把上下文拼入 prompt 调用 DeepSeek，最后返回回答和结构化引用来源。

## 当前能力

- Vue 工作台页面：文档上传、智能问答、模型选择、后端状态检查、检索调试、引用来源展示。
- Spring Boot 后端：统一响应、参数校验、全局异常处理、CORS 配置、Actuator 健康检查。
- DeepSeek API 对接：通过环境变量读取 API Key、Base URL、模型名和超时时间，支持真实调用和无 Key 模拟回答。
- 文档上传：支持 `.txt`、`.md`、`.markdown`。
- 文本解析：按 UTF-8 读取文本，返回字符数和预览片段。
- 文本切分：按 500 字符切分 chunk，保留 80 字符 overlap。
- H2 持久化：使用 `JdbcTemplate` 保存 documents 和 document_chunks，后端重启后文档不会丢失。
- 文档管理：支持查询、删除和同名文件校验，可在前端查看每个 chunk 的内容、字符数和位置范围。
- 关键词检索版 RAG：从 chunks 中检索 Top-K 相关片段并拼入 prompt。
- 中文检索优化：对中文问题做轻量 2-gram 匹配。
- 引用来源：返回文件名、chunk 编号、score 和片段预览。
- 检索调试：可以只检索不调用大模型，用于节省 API 额度并排查 RAG 链路。
- 问答历史持久化：保存每次提问、回答、模型和引用来源快照，支持前端恢复查看与清空。

## 技术栈

前端：

- Vue 3
- Vite
- 原生 CSS

后端：

- Java 21
- Spring Boot 3.3
- Spring Web
- Validation
- Actuator
- JDBC
- H2 Database
- Maven

大模型：

- DeepSeek Chat Completions API
- OpenAI-compatible request format

## 项目结构

```text
D:\AI_Project
├── backend
│   ├── src/main/java/com/resume/rag
│   │   ├── chat        # 聊天接口、请求 DTO、响应 DTO
│   │   ├── common      # 统一响应和全局异常处理
│   │   ├── config      # CORS 配置
│   │   ├── document    # 文档上传、解析、chunk 切分、数据库存储
│   │   ├── health      # 健康检查接口
│   │   ├── llm         # DeepSeek API 客户端与配置
│   │   └── retrieval   # 关键词检索和检索调试接口
│   ├── src/main/resources
│   │   ├── application.yml
│   │   └── schema.sql  # H2 表结构初始化脚本
│   └── src/test/java   # 后端接口与服务测试
├── frontend
│   ├── src/App.vue     # 前端工作台页面
│   └── src/styles.css  # 页面样式
├── docs
│   └── resume-interview.md
└── README.md
```

## 启动前端

首次安装依赖：

```bash
cd frontend
npm install
```

开发模式：

```bash
npm run dev
```

访问：

```text
http://127.0.0.1:5173
```

如果使用已构建的静态页面：

```bash
cd frontend
npm run build
cd dist
python -m http.server 8088 --bind 127.0.0.1
```

访问：

```text
http://127.0.0.1:8088
```

## 启动后端

```bash
cd backend
mvn spring-boot:run
```

健康检查：

```text
GET http://127.0.0.1:8080/api/health
```

## 配置 DeepSeek

不要把 API Key 写进代码、README 或提交到 Git。

在启动后端的同一个 PowerShell 窗口中设置：

```powershell
$env:DEEPSEEK_API_KEY="你的 API Key"
$env:DEEPSEEK_BASE_URL="https://api.deepseek.com"
$env:DEEPSEEK_MODEL="deepseek-v4-flash"
```

然后启动后端：

```powershell
cd D:\AI_Project\backend
mvn spring-boot:run
```

如果没有设置 `DEEPSEEK_API_KEY`，后端会返回模拟回答，方便本地联调。

## 数据库

当前使用 H2 文件数据库：

```text
backend/data/ragdb.mv.db
```

表结构由 `backend/src/main/resources/schema.sql` 初始化：

- `documents`：保存文档元信息和原始文本。
- `document_chunks`：保存每个文档切分后的 chunk。
- `chat_history`：保存问答历史、模型名称、引用数量和创建时间。
- `chat_history_citations`：保存历史回答对应的文件、chunk、分数和片段预览。

`backend/data/` 已加入 `.gitignore`，本地数据不会被提交。

H2 控制台：

```text
http://127.0.0.1:8080/h2-console
```

JDBC URL：

```text
jdbc:h2:file:./data/ragdb;MODE=PostgreSQL;DATABASE_TO_UPPER=false
```

## 核心接口

健康检查：

```text
GET /api/health
```

上传文档：

```text
POST /api/documents/upload
Content-Type: multipart/form-data
field: file
```

查看文档 chunks：

```text
GET /api/documents/{documentId}/chunks
```

查看文档列表：

```text
GET /api/documents
```

删除文档：

```text
DELETE /api/documents/{documentId}
```

聊天问答：

```text
POST /api/chat
Content-Type: application/json
```

请求示例：

```json
{
  "question": "RAG 的核心流程是什么？",
  "model": "deepseek-v4-flash",
  "temperature": 0.3,
  "maxTokens": 512
}
```

问答历史：

```text
GET /api/chat/history
DELETE /api/chat/history
```

检索调试：

```text
POST /api/retrieval/debug
Content-Type: application/json
```

请求示例：

```json
{
  "question": "权限如何控制？",
  "topK": 3
}
```

## 如何测试 RAG 链路

1. 启动后端和前端。
2. 上传一个 `.md` 或 `.txt` 文档。
3. 查看上传响应中的 `chunkCount`。
4. 在前端输入与文档相关的问题。
5. 先点击“只检索”，确认命中的 chunk 是否相关。
6. 再点击“发送”，调用 DeepSeek 生成回答。
7. 查看回答下方的引用来源。
8. 重启后端，再访问 chunks 或继续提问，确认文档已从数据库恢复。

后端日志中可以关注：

```text
Document parsed
Keyword retrieval completed
LLM request started
LLM request completed
```

## 已知限制

- 当前数据库是本地 H2，适合学习和演示，不是生产级数据库。
- 当前只支持 TXT 和 Markdown，暂不支持 PDF。
- 问答主链路使用关键词检索，向量检索当前作为 hashing embedding 对比实验。
- 当前没有用户权限和 Docker 自动化部署。

## 后续计划

- 将调试版 hashing embedding 替换为真实 embedding 模型。
- 支持 PDF 解析。
- 补齐系统架构图、数据库 E-R 图和固定演示数据。
- 增加 Docker Compose 部署和项目截图。

## 毕业设计材料

- 固定演示知识库：`docs/demo-knowledge-base.md`
- 答辩说明与系统图：`docs/graduation-defense-guide.md`
- 论文核心材料：`docs/thesis-core-materials.md`
