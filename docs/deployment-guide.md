# 第 20 次开发：项目部署说明与面试讲法

## 本次目标

这一步不继续加业务功能，而是补齐面试里会问到的部署说明。

目标岗位里写了 Linux 开发/部署经验、Nginx。你之前做过基于域名和内网穿透的公网访问，所以这份文档把部署分成两种方案：

- 方案 A：本地服务 + Cloudflare Tunnel，用于个人项目演示。
- 方案 B：Linux + Nginx + MySQL，用于生产式部署理解。

这样面试时既能讲你真实做过的事情，也能说明你理解更标准的公司部署方式。

## 当前项目服务组成

当前项目不是单个静态页面，而是多个服务组成：

```text
Vue 前端
Spring Boot 后端
Python embedding 服务
MySQL 数据库
DeepSeek API
```

本地端口：

```text
前端静态服务：http://127.0.0.1:8088
Spring Boot：http://127.0.0.1:8080
Python embedding：http://127.0.0.1:8001
MySQL：127.0.0.1:3306
```

## 方案 A：本地服务 + Cloudflare Tunnel

这个方案适合个人项目演示，不需要买服务器。

结构：

```text
用户浏览器
-> 你的域名
-> Cloudflare
-> Tunnel / 内网穿透
-> 本地电脑上的前端和后端服务
```

本地启动服务：

```powershell
cd D:\AI_Project\embedding-service
python app.py
```

```powershell
cd D:\AI_Project\backend
$env:SPRING_PROFILES_ACTIVE="mysql"
$env:MYSQL_PASSWORD="你的 MySQL 密码"
$env:DEEPSEEK_API_KEY="你的 DeepSeek Key"
mvn spring-boot:run
```

```powershell
cd D:\AI_Project\frontend
npm run build
cd dist
python -m http.server 8088 --bind 127.0.0.1
```

Cloudflare Tunnel 可以把本地端口映射到公网域名。

常见映射方式：

```text
https://你的域名        -> http://127.0.0.1:8088
https://api.你的域名    -> http://127.0.0.1:8080
```

如果前端调用后端，需要把前端里的 API 地址改成公网 API 域名，例如：

```text
https://api.你的域名
```

当前前端代码里是：

```text
http://127.0.0.1:8080
```

所以真正用公网演示时，要改成可配置环境变量或公网地址。

### 方案 A 的优点

- 不需要买服务器。
- 适合临时演示项目。
- 可以绑定自己的域名。
- 方便快速给面试官或朋友看效果。

### 方案 A 的限制

- 服务实际跑在你本地电脑。
- 电脑关机或网络断开后，公网访问就不可用。
- 不适合生产环境长期运行。
- MySQL、Python、Spring Boot 都依赖本机状态。

## 方案 B：Linux + Nginx + MySQL

这是公司项目更常见的部署方式。

结构：

```text
用户浏览器
-> 域名
-> Nginx
-> Vue dist 静态文件

用户请求 /api
-> Nginx
-> Spring Boot 8080

Spring Boot
-> Python embedding 8001
-> MySQL 3306
-> DeepSeek API
```

## Linux 上的目录示例

```text
/opt/rag-knowledge
├── frontend-dist
├── backend
│   └── rag-knowledge-backend.jar
├── embedding-service
│   └── app.py
└── logs
```

## 前端部署

本地或服务器上构建：

```bash
cd frontend
npm run build
```

把 `dist` 目录放到服务器：

```text
/opt/rag-knowledge/frontend-dist
```

Nginx 托管这个目录。

## 后端部署

打包 Spring Boot：

```bash
cd backend
mvn clean package
```

启动 jar：

```bash
export SPRING_PROFILES_ACTIVE=mysql
export MYSQL_URL="jdbc:mysql://127.0.0.1:3306/rag_knowledge?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
export MYSQL_USERNAME="root"
export MYSQL_PASSWORD="你的 MySQL 密码"
export DEEPSEEK_API_KEY="你的 DeepSeek Key"

java -jar rag-knowledge-backend.jar
```

生产环境更推荐用 systemd 管理进程，而不是手动开窗口运行。

## Python embedding 服务部署

启动：

```bash
cd /opt/rag-knowledge/embedding-service
python3 app.py
```

生产环境也推荐用 systemd 管理。

Spring Boot 默认调用：

```text
http://127.0.0.1:8001
```

如果 Python 服务部署在其他机器，可以设置：

```bash
export EMBEDDING_BASE_URL="http://模型服务地址:8001"
```

## Nginx 配置示例

示例配置：

```nginx
server {
    listen 80;
    server_name your-domain.com;

    root /opt/rag-knowledge/frontend-dist;
    index index.html;

    location / {
        try_files $uri $uri/ /index.html;
    }

    location /api/ {
        proxy_pass http://127.0.0.1:8080/api/;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

这个配置的含义：

- `/` 访问前端页面。
- `/api/` 转发到 Spring Boot。
- Python embedding 服务不直接暴露公网，只给 Spring Boot 内部调用。

## MySQL 部署

创建数据库：

```sql
CREATE DATABASE rag_knowledge
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_unicode_ci;
```

启动 Spring Boot 后，`schema-mysql.sql` 会初始化表结构。

验证：

```sql
USE rag_knowledge;
SHOW TABLES;
SELECT COUNT(*) FROM documents;
SELECT COUNT(*) FROM document_chunks;
```

## 部署后如何验证

1. 访问前端域名，确认页面打开。
2. 访问后端健康检查：

```text
https://your-domain.com/api/health
```

3. 上传文档，确认页面显示文档列表。
4. 在 MySQL 查询 documents 和 document_chunks。
5. 点击只检索，确认关键词检索正常。
6. 点击向量检索，确认 Python embedding 服务正常。
7. 点击发送，确认 DeepSeek 调用正常。

## 常见问题

**前端能打开，但接口失败**

检查 Nginx `/api/` 反向代理配置。

**后端启动失败**

检查 Java 版本、MySQL 环境变量、端口 8080 是否被占用。

**向量检索失败**

检查 Python 服务是否启动：

```bash
curl http://127.0.0.1:8001/health
```

**大模型调用失败**

检查 `DEEPSEEK_API_KEY`、余额、网络和后端日志。

**数据库连接失败**

检查 MySQL 服务、账号密码、数据库名和端口 3306。

## 面试怎么讲

可以这样说：

我之前做过基于域名和内网穿透的公网访问，可以把本地服务通过 Cloudflare 暴露到公网，适合个人项目演示。

对于生产部署，我理解更标准的方式是把前端 dist、Spring Boot 后端、Python embedding 服务和 MySQL 部署到 Linux 服务器上。Nginx 负责托管前端静态资源，并把 `/api` 请求反向代理到 Spring Boot。Python embedding 服务不直接暴露公网，而是由 Spring Boot 在内网调用。

这个项目里我把部署分成了演示方案和生产式方案：演示时可以用 Cloudflare Tunnel，生产环境则使用 Linux + Nginx + MySQL + 后端 jar + Python 服务。

## 简历可以这样写

```text
了解前后端分离项目部署流程，熟悉本地服务通过 Cloudflare Tunnel 暴露公网的演示方式，并掌握 Linux + Nginx 反向代理、Spring Boot Jar、Python 模型服务与 MySQL 的部署架构设计。
```

如果不想写太满，可以写：

```text
具备项目公网演示和部署配置经验，使用 Cloudflare Tunnel 暴露本地服务，并整理 Linux + Nginx + MySQL 的生产式部署方案。
```

## 需要避免的说法

不要说：

```text
我有完整生产环境部署经验。
```

更稳的说法是：

```text
我做过个人项目公网演示，也理解 Linux + Nginx 的生产部署方式。
```

这样真实，不容易被追问穿。
