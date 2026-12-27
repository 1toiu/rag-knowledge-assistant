# 数据库设计与知识条目同步机制

## 11 张核心数据表

对照开题报告，系统数据库共设计 11 张数据表：原有的 `documents`、`document_chunks`、`chat_history`、`chat_history_citations` 四张表用于文档切分与问答历史持久化；新增的 `users`、`roles`、`user_roles` 用于用户与角色管理；`categories`、`tags`、`knowledge_entries`、`knowledge_entry_tags` 用于结构化知识管理与分类标签组织。

## 外键级联与数据一致性

不同业务关系采用差异化的外键删除策略：
1. 删除原始文档时，`document_chunks` 通过 `ON DELETE CASCADE` 自动清理对应片段。
2. 删除问答历史时，`chat_history_citations` 通过 `ON DELETE CASCADE` 同步清理引用快照；但引用快照中的文档编号不设外键，确保原文档删除后历史回答依然保留出处信息。
3. 删除用户、分类或标签时，中间表 `user_roles` 与 `knowledge_entry_tags` 级联删除关联行，而 `knowledge_entries` 表对 `author_id` 和 `category_id` 采用 `ON DELETE SET NULL`，避免误删有价值的知识正文。

## 知识条目与检索同步

在线新建或编辑知识条目时，后端在同一数据库事务中将标题与正文按 500 字符 / 80 字符重叠切分为 `document_chunks`，并通过 `knowledge_entries.document_id` 关联到标记为 `entry` 类型的 `documents` 记录。修改条目后系统原地重建对应切片，使旧内容立刻失效、新内容立刻参与检索；文档管理列表则通过过滤 `extension <> 'entry'` 与上传文件保持清晰分离。
