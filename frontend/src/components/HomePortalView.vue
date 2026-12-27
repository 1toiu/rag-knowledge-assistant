<script setup>
import { computed } from "vue";
import { ChatDotRound, Collection, Document, PriceTag } from "@element-plus/icons-vue";

const props = defineProps({
  currentUser: { type: Object, required: true },
  isAdmin: { type: Boolean, default: false },
  documents: { type: Array, default: () => [] },
  knowledgeEntries: { type: Array, default: () => [] },
  categories: { type: Array, default: () => [] },
  tags: { type: Array, default: () => [] },
  chatHistory: { type: Array, default: () => [] },
});

const emit = defineEmits(["navigate", "open-document", "open-entry", "open-history"]);

const totalDocChunks = computed(() =>
  props.documents.reduce((sum, doc) => sum + (doc.chunkCount || 0), 0),
);

const totalEntryChunks = computed(() =>
  props.knowledgeEntries.reduce((sum, entry) => sum + (entry.chunkCount || 0), 0),
);
</script>

<template>
  <div class="page-stack">
    <section class="portal-banner">
      <div>
        <el-tag :type="isAdmin ? 'success' : 'primary'" effect="light" size="small">
          {{ currentUser.roleName }}
        </el-tag>
        <h2>欢迎回来，{{ currentUser.username }}</h2>
        <p>
          {{
            isAdmin
              ? "你可以上传文档、维护知识条目与分类标签、管理系统账号，并开展 RAG 智能问答与检索对比。"
              : "你可以浏览知识条目与原始文档、按分类与标签筛选资料，并在智能问答页进行检索与提问。"
          }}
        </p>
      </div>
      <div class="portal-actions">
        <el-button type="primary" :icon="ChatDotRound" @click="emit('navigate', 'chat')">
          开始智能问答
        </el-button>
        <el-button :icon="Collection" @click="emit('navigate', 'entries')">
          知识条目
        </el-button>
        <el-button :icon="Document" @click="emit('navigate', 'library')">
          文档管理
        </el-button>
        <el-button :icon="PriceTag" @click="emit('navigate', 'taxonomy')">
          分类与标签
        </el-button>
      </div>
    </section>

    <section class="stat-grid">
      <el-card class="stat-card" shadow="never">
        <div class="stat-label">原始文档</div>
        <div class="stat-value">{{ documents.length }}</div>
        <div class="stat-sub">已切分 {{ totalDocChunks }} 个 chunks</div>
      </el-card>
      <el-card class="stat-card" shadow="never">
        <div class="stat-label">结构化知识条目</div>
        <div class="stat-value">{{ knowledgeEntries.length }}</div>
        <div class="stat-sub">同步 {{ totalEntryChunks }} 个可检索 chunks</div>
      </el-card>
      <el-card class="stat-card" shadow="never">
        <div class="stat-label">分类与标签</div>
        <div class="stat-value">{{ categories.length }} / {{ tags.length }}</div>
        <div class="stat-sub">{{ categories.length }} 个分类 · {{ tags.length }} 个标签</div>
      </el-card>
      <el-card class="stat-card" shadow="never">
        <div class="stat-label">我的问答历史</div>
        <div class="stat-value">{{ chatHistory.length }}</div>
        <div class="stat-sub">当前账号独立持久化保存</div>
      </el-card>
    </section>

    <section class="portal-lists-grid">
      <el-card class="surface-card" shadow="never">
        <template #header>
          <div class="card-header-row">
            <div>
              <h3>最近知识条目</h3>
              <p class="card-header-sub">点击可查看详情与同步切分片段</p>
            </div>
            <el-button link type="primary" @click="emit('navigate', 'entries')">全部</el-button>
          </div>
        </template>
        <el-empty v-if="!knowledgeEntries.length" description="暂无知识条目" :image-size="60" />
        <div v-else class="mini-list">
          <button
            v-for="entry in knowledgeEntries.slice(0, 5)"
            :key="entry.id"
            type="button"
            class="mini-item"
            @click="emit('open-entry', entry)"
          >
            <strong>{{ entry.title }}</strong>
            <span>{{ entry.categoryName || "未分类" }} · {{ entry.chunkCount }} chunks · {{ entry.updatedAtLabel }}</span>
          </button>
        </div>
      </el-card>

      <el-card class="surface-card" shadow="never">
        <template #header>
          <div class="card-header-row">
            <div>
              <h3>最近上传文档</h3>
              <p class="card-header-sub">TXT / Markdown 解析记录</p>
            </div>
            <el-button link type="primary" @click="emit('navigate', 'library')">全部</el-button>
          </div>
        </template>
        <el-empty v-if="!documents.length" description="暂未上传文档" :image-size="60" />
        <div v-else class="mini-list">
          <button
            v-for="doc in documents.slice(0, 5)"
            :key="doc.documentId"
            type="button"
            class="mini-item"
            @click="emit('open-document', doc)"
          >
            <strong>{{ doc.fileName }}</strong>
            <span>{{ doc.type }} · {{ doc.charCount }} 字符 · {{ doc.chunkCount }} chunks</span>
          </button>
        </div>
      </el-card>

      <el-card class="surface-card" shadow="never">
        <template #header>
          <div class="card-header-row">
            <div>
              <h3>最近问答历史</h3>
              <p class="card-header-sub">点击可在问答页恢复回答与引用</p>
            </div>
            <el-button link type="primary" @click="emit('navigate', 'logs')">全部</el-button>
          </div>
        </template>
        <el-empty v-if="!chatHistory.length" description="暂无问答记录" :image-size="60" />
        <div v-else class="mini-list">
          <button
            v-for="item in chatHistory.slice(0, 5)"
            :key="item.id"
            type="button"
            class="mini-item"
            @click="emit('open-history', item)"
          >
            <strong>{{ item.question }}</strong>
            <span>{{ item.model }} · {{ item.citationCount }} 个引用 · {{ item.createdAtLabel }}</span>
          </button>
        </div>
      </el-card>
    </section>
  </div>
</template>
