# 智库问答开发记录

每次新增功能或修复问题时，在顶部按日期追加记录，写明用户能看到的变化、复现或演示步骤、验证结果和未验证项。涉及数据库变更时，补充升级与回退方法。每项独立改动使用一条中文 Git 提交说明。

## 2026-12-27 完成核心功能测试、双检索对比实验与论文核心材料同步

- **固定测试语料与问题集**　在 `docs/experiments/` 下建立 3 篇主题各异的 Markdown 测试文档、1 条同步知识条目（合计 7 个 chunks）以及 15 道带参考答案与预期来源的测试题（覆盖原词匹配、近义口语改写、知识条目同步与库外无关问题 4 类）。
- **可复现实验脚本**　新增 `scripts/run_retrieval_experiment.py`，在隔离端口（`18080` / `18001`）和内存 H2 实例上拉起真实的 Spring Boot 打包 JAR 与 Python Embedding 服务，自动完成权限边界检查（401/403）、15 题 × 3 轮双检索对比实测与核心接口响应时间基准测试。
- **真实实验结论（见 `docs/experiments/experiment-report.md`）**　库内 13 题关键词检索 Hit@1 为 `76.9%`（10/13）、Hit@3 为 `100%`，平均耗时 `14.73 ms`；64 维 Hashing 向量检索 Hit@1 为 `61.5%`（8/13）、Hit@3 为 `100%`，平均耗时 `46.45 ms`（约关键词检索的 `3.15` 倍）。实验客观呈现了哈希向量在口语改写和库外问题上的碰撞局限，以及关键词检索后续增加停用词与分数阈值的改进方向。
- **论文材料同步**　同步更新 `docs/thesis-core-materials.md` 至最新 11 张表、双角色权限、知识条目与分类标签、Vue 3 + Element Plus 前端、24 项自动化测试及本次真实实验数据，保持代码、开题报告与论文材料一致。
- **验证结果**　`scripts/run_retrieval_experiment.py` 端到端实测通过并生成 `docs/experiments/experiment-results.json`；后端 `mvn test`（24 项）与前端 `npm run build` 保持通过。

## 2026-12-27 引入 Element Plus 完成前端界面组件化升级与功能整合

- **组件库与主题风格**　在 `frontend` 中引入 `element-plus` 与 `@element-plus/icons-vue`，全局配置中文语言包 `zhCn`，通过 CSS 变量覆盖主色调为原系统的浅绿色系（`#0f9b8e`），保持整体简约风格一致。
- **页面组件化拆分（对照开题报告 9 类页面）**　将原单体 `App.vue` 拆分为 `src/api/client.js` 与 9 个职责清晰的页面组件：
  - `AuthView.vue`：双栏门户式登录与注册页（系统能力介绍、后端在线状态、表单校验、演示账号一键填入）。
  - `HomePortalView.vue`：新增「系统主页」，展示文档数/知识条目数/分类标签数/个人问答历史数 4 项概览指标、快捷入口及最近条目/文档/问答列表。
  - `ChatWorkspaceView.vue`：智能问答页（知识库速览、Top-K 滑块、关键词检索/向量检索/DeepSeek 发送、结构化引用来源卡片）。
  - `DocumentsView.vue`：文档管理页（搜索筛选、`el-table` 表格、Chunk 详情弹窗、上传与删除）。
  - `KnowledgeEntriesView.vue`：知识条目管理页（关键词/分类/标签多条件筛选、`el-table`、详情弹窗、新建/编辑弹窗支持多标签选择）。
  - `TaxonomyView.vue`：分类与标签管理页（双栏卡片与表格、一键跳转筛选、弹窗重命名与删除）。
  - `HistoryLogsView.vue`：问答历史与检索对比页（`el-tabs` 切换「我的问答历史」与「本次检索对比记录」，支持一键回看）。
  - `UsersView.vue`：管理员用户管理页（角色与启用状态 `el-tag` 展示与操作确认）。
  - `SettingsView.vue`：系统设置页（账号安全修改密码表单与 `el-descriptions` 系统架构概览）。
- **交互与异常体验优化**　用 `ElMessage`、`ElMessageBox.confirm`、`ElMessageBox.prompt`、`v-loading`、`el-empty`、`el-alert` 全面替换原生 `window.confirm`/`window.prompt`，并完整保留后端离线中文提示与重启后自动恢复登录态逻辑。
- **验证结果**　`frontend` 执行 `npm run build` 构建通过；后端 `mvn test` 24 项保持全部通过（本次未改后端接口与数据库）。
- **待验证项**　尚未在真实浏览器中逐页点击核对桌面端与窄屏显示效果及论文截图。

## 2026-12-22 实现知识条目管理与分类、标签管理（含检索同步）

- **分类与标签管理**　新增 `GET/POST/PUT/DELETE /api/categories` 与 `/api/tags` 接口（返回各分类/标签关联的条目数，校验重名）。删除分类或标签时依靠数据库外键约束保留知识条目正文。
- **知识条目管理与检索同步**　新增 `GET/POST/PUT/DELETE /api/knowledge-entries` 与详情接口 `GET /api/knowledge-entries/{id}`，支持按关键词、分类、标签组合筛选。创建和编辑知识条目时，在事务内自动将标题与正文按 500 字符 / 80 字符重叠切分为 `document_chunks` 并绑定 `knowledge_entries.document_id`（`extension = 'entry'`），编辑或删除后立即同步刷新检索库；同时 `GET /api/documents` 仅展示用户上传的原始文档，避免混杂。
- **权限边界**　在 `AuthInterceptor` 中补充规则：普通用户可浏览、筛选和查看知识条目、分类与标签；新增、修改、删除均强制要求 `ADMIN` 角色（普通用户返回 `403`）。
- **前端界面**　侧边栏新增「知识条目」和「分类标签」两个页面，支持多条件筛选、条目详情弹窗、一键查看同步 chunks、管理员新建/编辑弹窗（含分类下拉与多标签勾选）以及分类/标签的增删改与一键跳转筛选；顶部全局搜索同步支持知识条目。
- **数据库变更**　完全复用现有 11 张表结构（`categories`、`tags`、`knowledge_entries`、`knowledge_entry_tags`、`documents`、`document_chunks`），无需新增表或改列，升级与回退均无结构影响。
- **验证结果**　新增 `KnowledgeManagementTest` 验证分类/标签/条目增删改查、多条件筛选、编辑后旧词失效/新词命中、删除分类标签保留正文、删除条目清理检索片段以及普通用户 `403` 权限拦截；后端 `mvn test` 全部 24 项通过，前端 `npm run build` 构建通过。
- **待验证项**　尚未在浏览器中手点新增/编辑知识条目后立刻发起真实 DeepSeek 问答核对引用展示。

## 2026-12-22 修复向量检索 400 报错与后端离线登录体验

- **问题 1（向量检索 HTTP 400）**　Java `RestClient` 默认按 `Transfer-Encoding: chunked` 发送请求体，未携带 `Content-Length`，而 `embedding-service/app.py` 仅按 `Content-Length` 读取请求体，导致读取到空内容并返回 `400 text is required`。
- **修复 1**　在 `EmbeddingClient` 中先序列化 JSON 字节数组并显式设置 `Content-Length`，同时区分 HTTP 错误状态码与服务未启动错误；在 `embedding-service/app.py` 中补充 `Transfer-Encoding: chunked` 请求体读取支持，双端兼容。
- **问题 2（后端离线时的前端登录提示）**　后端停机期间前端登录接口解析代理空响应会显示英文 `Unexpected end of JSON input`，且刷新页面会清空本地有效 Token。
- **修复 2**　在 `frontend/src/App.vue` 中对非 JSON/5xx 代理响应给出明确中文提示；仅在后端返回 `401` 时清空登录态，后端重启后点击「刷新」可自动恢复登录状态。
- **验证结果**　新增 `EmbeddingClientTest` 验证真实 HTTP 请求携带 `Content-Length`；Python 向量服务实测 `Content-Length` 与 `chunked` 两种请求均返回 `200`；`mvn test`（22 项）与 `npm run build` 全部通过。

## 2026-12-21 实现用户登录注册、角色权限控制与问答历史隔离

- **用户与认证**　新增 `POST /api/auth/register`、`POST /api/auth/login`、`GET /api/auth/me`、`PUT /api/auth/password`。密码使用 `PBKDF2WithHmacSHA256` 加随机盐哈希存储，登录后签发 `HMAC-SHA256` 签名 Bearer Token。系统启动时自动幂等初始化 `ADMIN`（管理员）和 `USER`（普通用户）角色，以及默认演示账号 `admin / admin123`、`user / user123`（均可通过环境变量覆盖）。
- **角色权限校验**　通过 Spring `HandlerInterceptor` 在后端拦截 `/api/**`（放行 `/api/health`、`/api/auth/login`、`/api/auth/register`）。未登录返回 `401`，普通用户访问管理员接口（文档上传、文档删除、用户管理 `/api/users/**`）返回 `403`。
- **用户管理与历史隔离**　新增管理员接口 `GET /api/users`、`PUT /api/users/{userId}/role`、`PUT /api/users/{userId}/status`（禁止禁用自己或移除最后一名可用管理员）。为 `chat_history` 增加 `user_id` 外键列，问答历史查询与清空按当前登录用户隔离，互不影响。
- **前端界面**　新增登录与注册页（含默认演示账号一键填入）、顶栏当前用户与角色徽章、管理员专属「用户管理」页面、普通用户文档只读提示，以及系统设置页内的「修改密码」表单和 11 张表说明。
- **升级与回退**　`schema.sql` 通过 `ALTER TABLE chat_history ADD COLUMN IF NOT EXISTS user_id VARCHAR(64)` 兼容已有 H2 库，`AuthDataInitializer` 启动时也会检查补列，兼容旧表数据；回退时移除 `chat_history.user_id` 外键及列即可。
- **验证结果**　新增 `AuthAndPermissionTest` 覆盖未登录拦截、注册登录改密、普通用户 403 拦截、管理员修改角色与禁用后旧 Token 立即失效、以及双用户问答历史隔离。后端执行 `mvn test`，21 项测试全部通过；前端执行 `npm run build` 构建通过。
- **待验证项**　尚未在浏览器中手点登录/切换角色完整演示，也尚未连接本机 `MySQL81` 实库验证。

## 2026-12-21 数据库结构扩展至 11 张表

- **改动内容**　对照开题报告，在 `backend/src/main/resources/schema.sql`（H2）和 `backend/src/main/resources/schema-mysql.sql`（MySQL 8.1）原有 4 张表基础上，新增 `users`、`roles`、`user_roles`、`categories`、`tags`、`knowledge_entries`、`knowledge_entry_tags` 共 7 张表及外键约束，合计 11 张表。
- **级联策略**　删除用户、分类或标签时，`user_roles` 与 `knowledge_entry_tags` 关联记录级联清理，`knowledge_entries` 通过 `ON DELETE SET NULL` 保留知识正文。
- **升级与回退**　建表脚本均使用 `CREATE TABLE IF NOT EXISTS`，支持在现有数据库上重复执行；回退时按外键依赖逆序删除新增 7 张表即可，不影响原有 4 张表数据。
- **验证结果**　新增 `KnowledgeSchemaTest` 验证外键约束与删除行为；H2 环境下执行 `mvn test`，全部 16 项自动化测试通过。此前已在独立 MySQL 8.1 实例验证 11 张表创建及重复执行无报错。
- **待验证项**　尚未直接连接本机 `MySQL81` 中的 `rag_knowledge` 数据库并启动 `SPRING_PROFILES_ACTIVE=mysql` 完整读写验证。

## 2026-12-18 修复开发环境误报后端离线

- Vite 开发服务器将同源 `/api/` 请求转发至本机 8080，解决 5173 端口直接访问后端被跨域策略拒绝的问题。生产构建仍沿用原接口地址。
- 在 localhost:5173 验证健康检查返回 UP，文档列表返回 200。带和不带 Expect 请求头的空文件上传均触发后端空文件校验，未写入文档。前端构建通过。

## 2026-12-15 前端恢复构建

- **问题**　原版本 `c4bb252` 的 `frontend/src/App.vue` 中段缺失，后半段字节错位，Vite 无法编译页面。
- **修复**　恢复页面模板和文档上传、删除逻辑，重建导航、搜索、问答历史加载、回看及清空操作。清空历史前会弹窗确认。数据库结构未变。
- **验证**　在 `frontend` 执行 `npm ci` 和 `npm run build` 成功。用 Vue 服务端渲染检查智能问答、知识库、检索记录、系统设置四个页面的初始状态，均成功生成 HTML。在 `backend` 执行 `mvn test`，H2 测试环境下 14 项通过。
- **待联调**　在独立演示库中上传一份含特定日期的 Markdown 文件，询问该日期，核对引用片段，刷新后从检索记录中打开历史回答，检查日期和出处是否一致。尚未验证浏览器交互、MySQL 实库及真实模型调用。

## 后续开发计划

以下项目按开题设计整理，勾选前需完成对应验证。

- [ ] 跑通上述演示流程，分别记录模拟回答和真实模型的结果。
- [x] 验证 MySQL 建表、数据保存及重启后读取。保留 H2 用于自动测试。
- [x] 实现登录和用户管理，区分管理员与普通用户的操作范围，在后端执行权限校验。
- [x] 支持知识条目的新增、查看、修改和删除，编辑后同步更新检索内容。
- [x] 管理分类和标签，支持按标题、分类、标签筛选条目。
- [x] 用 Vue 3 和 Element Plus 补齐门户、登录及管理页面，检查加载、空数据和异常提示。
- [x] 准备有明确参考答案和出处的测试问题，记录检索命中情况、回答依据和响应时间。
