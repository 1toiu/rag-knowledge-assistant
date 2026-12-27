<script setup>
import { computed, ref } from "vue";
import { Plus, Search, Refresh, View, Edit, Delete, Document } from "@element-plus/icons-vue";

const props = defineProps({
  isAdmin: { type: Boolean, default: false },
  entries: { type: Array, default: () => [] },
  categories: { type: Array, default: () => [] },
  tags: { type: Array, default: () => [] },
  isLoading: { type: Boolean, default: false },
  isSaving: { type: Boolean, default: false },
  deletingEntryId: { type: String, default: "" },
  error: { type: String, default: "" },
  filterKeyword: { type: String, default: "" },
  filterCategoryId: { type: String, default: "" },
  filterTagId: { type: String, default: "" },
});

const emit = defineEmits([
  "update:filterKeyword",
  "update:filterCategoryId",
  "update:filterTagId",
  "search",
  "reset",
  "save-entry",
  "delete-entry",
  "open-chunks",
]);

const keywordModel = computed({
  get: () => props.filterKeyword,
  set: (v) => emit("update:filterKeyword", v),
});
const categoryModel = computed({
  get: () => props.filterCategoryId,
  set: (v) => emit("update:filterCategoryId", v),
});
const tagModel = computed({
  get: () => props.filterTagId,
  set: (v) => emit("update:filterTagId", v),
});

const totalEntryChunks = computed(() =>
  props.entries.reduce((sum, entry) => sum + (entry.chunkCount || 0), 0),
);

const detailDialogVisible = ref(false);
const activeEntry = ref(null);

const editorDialogVisible = ref(false);
const editingEntryId = ref("");
const formTitle = ref("");
const formCategoryId = ref("");
const formTagIds = ref([]);
const formContent = ref("");
const formError = ref("");

function openDetail(entry) {
  activeEntry.value = entry;
  detailDialogVisible.value = true;
}

function openCreate() {
  if (!props.isAdmin) return;
  editingEntryId.value = "";
  formTitle.value = "";
  formCategoryId.value = "";
  formTagIds.value = [];
  formContent.value = "";
  formError.value = "";
  editorDialogVisible.value = true;
}

function openEdit(entry) {
  if (!props.isAdmin) return;
  detailDialogVisible.value = false;
  editingEntryId.value = entry.id;
  formTitle.value = entry.title;
  formCategoryId.value = entry.categoryId || "";
  formTagIds.value = (entry.tags || []).map((t) => t.id);
  formContent.value = entry.content;
  formError.value = "";
  editorDialogVisible.value = true;
}

function submitForm() {
  formError.value = "";
  const title = formTitle.value.trim();
  const content = formContent.value.trim();
  if (!title || !content) {
    formError.value = "请填写知识标题和正文内容。";
    return;
  }
  emit("save-entry", {
    id: editingEntryId.value,
    payload: {
      title,
      content,
      categoryId: formCategoryId.value || null,
      tagIds: formTagIds.value,
    },
    onSuccess: () => {
      editorDialogVisible.value = false;
    },
    onError: (msg) => {
      formError.value = msg;
    },
  });
}

defineExpose({ openDetail });
</script>

<template>
  <div class="page-stack">
    <section class="stat-grid">
      <el-card class="stat-card" shadow="never">
        <div class="stat-label">当前筛选条目数</div>
        <div class="stat-value">{{ entries.length }}</div>
        <div class="stat-sub">结构化知识条目</div>
      </el-card>
      <el-card class="stat-card" shadow="never">
        <div class="stat-label">同步可检索 Chunks</div>
        <div class="stat-value">{{ totalEntryChunks }}</div>
        <div class="stat-sub">编辑保存后自动重建索引</div>
      </el-card>
      <el-card class="stat-card" shadow="never">
        <div class="stat-label">可选分类</div>
        <div class="stat-value">{{ categories.length }}</div>
        <div class="stat-sub">单分类归属管理</div>
      </el-card>
      <el-card class="stat-card" shadow="never">
        <div class="stat-label">可选标签</div>
        <div class="stat-value">{{ tags.length }}</div>
        <div class="stat-sub">支持多标签关联</div>
      </el-card>
    </section>

    <el-card class="surface-card" shadow="never">
      <template #header>
        <div class="card-header-row">
          <div>
            <h3>知识条目列表</h3>
            <p class="card-header-sub">支持按标题/正文关键词、分类与标签组合筛选，保存后自动同步检索库</p>
          </div>
          <div style="display: flex; gap: 8px; flex-wrap: wrap;">
            <el-button :icon="Refresh" :loading="isLoading" @click="emit('search')">刷新</el-button>
            <el-button v-if="isAdmin" type="primary" :icon="Plus" @click="openCreate">
              新建知识条目
            </el-button>
            <el-tag v-else type="info" effect="plain">普通用户仅支持浏览与筛选</el-tag>
          </div>
        </div>
      </template>

      <el-alert
        v-if="error"
        :title="error"
        type="error"
        :closable="false"
        show-icon
        style="margin-bottom: 14px;"
      />

      <div class="filter-bar">
        <el-input
          v-model="keywordModel"
          :prefix-icon="Search"
          placeholder="按标题或正文关键词查询"
          clearable
          style="width: 260px;"
          @keyup.enter="emit('search')"
          @clear="emit('search')"
        />
        <el-select
          v-model="categoryModel"
          placeholder="全部分类"
          clearable
          style="width: 170px;"
          @change="emit('search')"
        >
          <el-option v-for="cat in categories" :key="cat.id" :label="cat.name" :value="cat.id" />
        </el-select>
        <el-select
          v-model="tagModel"
          placeholder="全部标签"
          clearable
          style="width: 170px;"
          @change="emit('search')"
        >
          <el-option v-for="tag in tags" :key="tag.id" :label="`#${tag.name}`" :value="tag.id" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="emit('search')">查询</el-button>
        <el-button @click="emit('reset')">重置</el-button>
      </div>

      <el-table v-loading="isLoading" :data="entries" stripe border empty-text="暂无匹配的知识条目">
        <el-table-column prop="title" label="知识标题" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <strong>{{ row.title }}</strong>
          </template>
        </el-table-column>
        <el-table-column label="所属分类" width="130">
          <template #default="{ row }">
            <el-tag v-if="row.categoryName" size="small" type="success" effect="light">
              {{ row.categoryName }}
            </el-tag>
            <el-tag v-else size="small" type="info" effect="plain">未分类</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="关联标签" min-width="170">
          <template #default="{ row }">
            <div v-if="row.tags?.length" class="tag-group">
              <el-tag v-for="t in row.tags" :key="t.id" size="small" effect="plain">#{{ t.name }}</el-tag>
            </div>
            <el-text v-else type="info" size="small">无标签</el-text>
          </template>
        </el-table-column>
        <el-table-column label="同步 Chunks" width="110" align="center">
          <template #default="{ row }">
            <el-tag size="small" type="primary" effect="plain">{{ row.chunkCount }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="authorName" label="作者" width="100">
          <template #default="{ row }">{{ row.authorName || "系统" }}</template>
        </el-table-column>
        <el-table-column prop="updatedAtLabel" label="更新时间" width="140" />
        <el-table-column label="操作" :width="isAdmin ? 290 : 185" fixed="right">
          <template #default="{ row }">
            <el-button size="small" :icon="View" plain @click="openDetail(row)">详情</el-button>
            <el-button
              v-if="row.documentId"
              size="small"
              :icon="Document"
              plain
              @click="emit('open-chunks', row)"
            >
              chunks
            </el-button>
            <el-button v-if="isAdmin" size="small" :icon="Edit" type="primary" plain @click="openEdit(row)">
              编辑
            </el-button>
            <el-button
              v-if="isAdmin"
              size="small"
              :icon="Delete"
              type="danger"
              plain
              :loading="deletingEntryId === row.id"
              @click="emit('delete-entry', row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog
      v-model="detailDialogVisible"
      :title="activeEntry?.title || '知识条目详情'"
      width="min(760px, 92vw)"
      destroy-on-close
    >
      <template v-if="activeEntry">
        <div class="tag-group" style="margin-bottom: 14px;">
          <el-tag type="success" effect="light">{{ activeEntry.categoryName || "未分类" }}</el-tag>
          <el-tag v-for="t in activeEntry.tags" :key="t.id" effect="plain">#{{ t.name }}</el-tag>
          <el-tag type="info" effect="plain">作者：{{ activeEntry.authorName || "系统" }}</el-tag>
          <el-tag type="primary" effect="plain">已同步 {{ activeEntry.chunkCount }} 个可检索 chunk</el-tag>
        </div>
        <div class="entry-detail-body">{{ activeEntry.content }}</div>
      </template>
      <template #footer>
        <el-button v-if="activeEntry?.documentId" @click="emit('open-chunks', activeEntry)">
          查看切分 chunks
        </el-button>
        <el-button v-if="isAdmin && activeEntry" type="primary" @click="openEdit(activeEntry)">
          编辑条目
        </el-button>
        <el-button @click="detailDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="editorDialogVisible"
      :title="editingEntryId ? '编辑知识条目' : '新建知识条目'"
      width="min(760px, 92vw)"
      destroy-on-close
    >
      <el-alert
        title="保存后将自动按 500 字符 / 80 字符重叠切分 chunks，立即参与关键词检索、向量检索与智能问答。"
        type="info"
        :closable="false"
        show-icon
        style="margin-bottom: 16px;"
      />

      <el-form label-position="top" @submit.prevent="submitForm">
        <el-form-item label="知识标题" required>
          <el-input v-model="formTitle" maxlength="255" show-word-limit placeholder="请输入简洁清晰的知识标题" />
        </el-form-item>

        <div class="two-col-grid">
          <el-form-item label="所属分类（可选）">
            <el-select v-model="formCategoryId" placeholder="暂不分类" clearable style="width: 100%;">
              <el-option v-for="cat in categories" :key="cat.id" :label="cat.name" :value="cat.id" />
            </el-select>
          </el-form-item>

          <el-form-item label="关联标签（可多选）">
            <el-select
              v-model="formTagIds"
              multiple
              collapse-tags
              collapse-tags-tooltip
              placeholder="选择关联标签"
              style="width: 100%;"
            >
              <el-option v-for="tag in tags" :key="tag.id" :label="`#${tag.name}`" :value="tag.id" />
            </el-select>
          </el-form-item>
        </div>

        <el-form-item label="知识正文" required>
          <el-input
            v-model="formContent"
            type="textarea"
            :rows="9"
            placeholder="请输入知识正文内容..."
          />
        </el-form-item>

        <el-alert
          v-if="formError"
          :title="formError"
          type="error"
          :closable="false"
          show-icon
        />
      </el-form>

      <template #footer>
        <el-button @click="editorDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="isSaving" @click="submitForm">
          保存并同步检索
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>
