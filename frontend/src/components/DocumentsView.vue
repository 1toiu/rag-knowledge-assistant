<script setup>
import { computed, ref } from "vue";
import { Upload, Search, View, Delete, Refresh } from "@element-plus/icons-vue";

const props = defineProps({
  isAdmin: { type: Boolean, default: false },
  documents: { type: Array, default: () => [] },
  isLoading: { type: Boolean, default: false },
  isUploading: { type: Boolean, default: false },
  deletingDocumentId: { type: String, default: "" },
  uploadMessage: { type: String, default: "" },
});

const emit = defineEmits(["upload-click", "refresh", "open-document", "delete-document"]);

const keyword = ref("");

const filteredDocuments = computed(() => {
  const q = keyword.value.trim().toLowerCase();
  if (!q) return props.documents;
  return props.documents.filter(
    (doc) =>
      doc.fileName?.toLowerCase().includes(q) ||
      doc.preview?.toLowerCase().includes(q) ||
      doc.type?.toLowerCase().includes(q),
  );
});

const totalChunks = computed(() =>
  props.documents.reduce((sum, doc) => sum + (doc.chunkCount || 0), 0),
);

const totalChars = computed(() =>
  props.documents.reduce((sum, doc) => sum + (doc.charCount || 0), 0),
);
</script>

<template>
  <div class="page-stack">
    <section class="stat-grid">
      <el-card class="stat-card" shadow="never">
        <div class="stat-label">文档总数</div>
        <div class="stat-value">{{ documents.length }}</div>
        <div class="stat-sub">支持 TXT / MD / Markdown</div>
      </el-card>
      <el-card class="stat-card" shadow="never">
        <div class="stat-label">切分 Chunks 总数</div>
        <div class="stat-value">{{ totalChunks }}</div>
        <div class="stat-sub">500 字符 / 80 字符重叠</div>
      </el-card>
      <el-card class="stat-card" shadow="never">
        <div class="stat-label">字符总量</div>
        <div class="stat-value">{{ totalChars }}</div>
        <div class="stat-sub">UTF-8 纯文本解析</div>
      </el-card>
      <el-card class="stat-card" shadow="never">
        <div class="stat-label">最新文档</div>
        <div class="stat-value" style="font-size: 16px; margin-top: 10px;">
          {{ documents[0]?.fileName || "暂无" }}
        </div>
        <div class="stat-sub">{{ documents[0]?.updatedAt || "等待上传" }}</div>
      </el-card>
    </section>

    <el-card class="surface-card" shadow="never">
      <template #header>
        <div class="card-header-row">
          <div>
            <h3>原始文档清单</h3>
            <p class="card-header-sub">上传后自动解析、切分并持久化，删除文档会级联清理对应 chunks</p>
          </div>
          <div style="display: flex; gap: 8px; flex-wrap: wrap;">
            <el-button :icon="Refresh" :loading="isLoading" @click="emit('refresh')">刷新</el-button>
            <el-button
              v-if="isAdmin"
              type="primary"
              :icon="Upload"
              :loading="isUploading"
              @click="emit('upload-click')"
            >
              上传文档
            </el-button>
            <el-tag v-else type="info" effect="plain">普通用户仅支持浏览与检索</el-tag>
          </div>
        </div>
      </template>

      <el-alert
        v-if="uploadMessage"
        :title="uploadMessage"
        type="info"
        :closable="false"
        show-icon
        style="margin-bottom: 14px;"
      />

      <div class="filter-bar">
        <el-input
          v-model="keyword"
          :prefix-icon="Search"
          placeholder="按文件名或预览内容筛选文档"
          clearable
          style="max-width: 320px;"
        />
      </div>

      <el-table v-loading="isLoading" :data="filteredDocuments" stripe border empty-text="暂无文档记录">
        <el-table-column prop="fileName" label="文件名" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <strong>{{ row.fileName }}</strong>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="95" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="light">{{ row.type }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="charCount" label="字符数" width="100" align="right" />
        <el-table-column prop="chunkCount" label="Chunks" width="95" align="center">
          <template #default="{ row }">
            <el-tag size="small" type="success" effect="plain">{{ row.chunkCount }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="preview" label="内容预览" min-width="240" show-overflow-tooltip />
        <el-table-column prop="updatedAt" label="上传时间" width="140" />
        <el-table-column label="操作" width="190" fixed="right">
          <template #default="{ row }">
            <el-button size="small" :icon="View" plain @click="emit('open-document', row)">
              查看 chunks
            </el-button>
            <el-button
              v-if="isAdmin"
              size="small"
              type="danger"
              plain
              :icon="Delete"
              :loading="deletingDocumentId === row.documentId"
              @click="emit('delete-document', row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>
