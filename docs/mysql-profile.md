# 第 16 次开发：MySQL 配置与岗位方向补强

## 为什么这一步要做 MySQL

目标岗位明确写了 MySQL、Linux 开发/部署经验。之前项目使用 H2 是为了本地学习和快速验证，现在新增 MySQL profile，是为了让项目更贴近真实部署环境。

当前策略不是删除 H2，而是保留两套环境：

- 默认环境：H2，适合本地学习、快速启动、跑测试。
- mysql 环境：MySQL，适合面试展示、部署讲解、贴合岗位要求。

这在真实项目里也很常见：开发、测试、生产环境使用不同配置，但业务代码保持一致。

## 新增文件

```text
backend/src/main/resources/application-mysql.yml
backend/src/main/resources/schema-mysql.sql
backend/src/main/resources/application-mysql-example.env
```

`application-mysql.yml` 负责 MySQL 连接配置。

`schema-mysql.sql` 负责 MySQL 建表。

`application-mysql-example.env` 记录需要设置的环境变量示例，不保存真实密码。

## MySQL 建库命令

先进入 MySQL，执行：

```sql
CREATE DATABASE rag_knowledge
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_unicode_ci;
```

查看数据库是否创建成功：

```sql
SHOW DATABASES;
```

切换数据库：

```sql
USE rag_knowledge;
```

查看表：

```sql
SHOW TABLES;
```

## PowerShell 启动 MySQL profile

在启动后端的同一个 PowerShell 窗口设置：

```powershell
$env:SPRING_PROFILES_ACTIVE="mysql"
$env:MYSQL_URL="jdbc:mysql://127.0.0.1:3306/rag_knowledge?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
$env:MYSQL_USERNAME="root"
$env:MYSQL_PASSWORD="你的 MySQL 密码"
$env:DEEPSEEK_API_KEY="你的 DeepSeek Key"
```

然后启动：

```powershell
cd D:\AI_Project\backend
mvn spring-boot:run
```

如果只是想用 H2，不设置 `SPRING_PROFILES_ACTIVE` 即可。

## MySQL 表结构

当前有两张核心表。

`documents`：

- id：文档 id。
- file_name：文件名。
- extension：文件后缀。
- size_bytes：文件大小。
- char_count：字符数。
- content：原始文本。
- uploaded_at：上传时间。

`document_chunks`：

- id：chunk id。
- document_id：关联文档 id。
- chunk_index：chunk 序号。
- start_offset：起始位置。
- end_offset：结束位置。
- char_count：字符数。
- content：chunk 文本。

`document_chunks.document_id` 外键关联 `documents.id`，并配置：

```sql
ON DELETE CASCADE
```

删除文档时，对应 chunks 会自动删除。

## 常见错误怎么排查

**Access denied for user**

用户名或密码错误。检查：

```powershell
echo $env:MYSQL_USERNAME
echo $env:MYSQL_PASSWORD
```

**Unknown database rag_knowledge**

数据库还没有创建。先执行：

```sql
CREATE DATABASE rag_knowledge
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_unicode_ci;
```

**Communications link failure**

MySQL 服务没有启动，或者端口不是 3306。检查：

```powershell
netstat -ano | findstr :3306
```

**Table does not exist**

检查 `schema-mysql.sql` 是否执行，或者 `spring.sql.init.mode` 是否为 `always`。

## 面试怎么讲

可以这样说：

我在项目中保留了 H2 和 MySQL 两套配置。H2 用于本地快速开发和自动化测试，MySQL 用于更接近部署环境的运行方式。

通过 Spring Profile 切换环境：默认不指定 profile 时使用 H2；设置 `SPRING_PROFILES_ACTIVE=mysql` 后，后端连接 MySQL，并执行 `schema-mysql.sql` 初始化表结构。

这样做的好处是业务代码不用改，只需要切换配置，就可以从本地演示环境迁移到更真实的数据库环境。

## 和岗位要求的对应关系

- MySQL：项目新增 MySQL profile 和 MySQL 建表脚本。
- RESTful API：后端提供文档上传、列表、删除、chunks 查询、聊天和检索调试接口。
- AI 应用集成：后端对接 DeepSeek API，实现 RAG 问答。
- 系统架构：前端、后端、数据库、大模型 API 分层清晰。
- 部署经验：下一步可以继续补 Nginx + Linux 部署说明。

## 下一步建议

下一步做 Python embedding 服务。这样可以补强岗位里的 Python、机器学习/深度学习基础、模型效果验证方向。
