<script setup>
import { ref } from "vue";
import { Plus, Edit, Delete, Filter, Refresh } from "@element-plus/icons-vue";

defineProps({
  isAdmin: { type: Boolean, default: false },
  categories: { type: Array, default: () => [] },
  tags: { type: Array, default: () => [] },
  isLoading: { type: Boolean, default: false },
  isSubmitting: { type: Boolean, default: false },
  error: { type: String, default: "" },
});

const emit = defineEmits([
  "refresh",
  "create-category",
  "rename-category",
  "delete-category",
  "create-tag",
  "rename-tag",
  "delete-tag",
  "filter-entries",
]);

const newCategoryName = ref("");
const newTagName = ref("");

function submitCategory() {
  const name = newCategoryName.value.trim();
  if (!name) return;
  emit("create-category", {
    name,
    onSuccess: () => {
      newCategoryName.value = "";
    },
  });
}

function submitTag() {
  const name = newTagName.value.trim();
  if (!name) return;
  emit("create-tag", {
    name,
    onSuccess: () => {
      newTagName.value = "";
    },
  });
}
</script>

<template>
  <div class="page-stack">
    <el-alert
      v-if="error"
      :title="error"
      type="error"
      :closable="false"
      show-icon
    />

    <div class="two-col-grid">
      <el-card class="surface-card" shadow="never">
        <template #header>
          <div class="card-header-row">
            <div>
              <h3>知识分类（{{ categories.length }}）</h3>
              <p class="card-header-sub">用于组织知识条目的主要归属，删除分类会保留知识正文</p>
            </div>
            <el-button :icon="Refresh" size="small" :loading="isLoading" @click="emit('refresh')">刷新</el-button>
          </div>
        </template>

        <form v-if="isAdmin" class="inline-add-bar" @submit.prevent="submitCategory">
          <el-input v-model="newCategoryName" placeholder="输入新分类名称（如：系统架构、课程笔记）" clearable />
          <el-button type="primary" native-type="submit" :icon="Plus" :loading="isSubmitting">新增</el-button>
        </form>

        <el-table v-loading="isLoading" :data="categories" stripe border empty-text="暂无分类">
          <el-table-column prop="name" label="分类名称" min-width="140">
            <template #default="{ row }">
              <strong>{{ row.name }}</strong>
            </template>
          </el-table-column>
          <el-table-column label="关联条目" width="95" align="center">
            <template #default="{ row }">
              <el-tag size="small" type="success" effect="light">{{ row.entryCount }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" :width="isAdmin ? 235 : 105" align="right">
            <template #default="{ row }">
              <el-button
                size="small"
                :icon="Filter"
                plain
                @click="emit('filter-entries', { categoryId: row.id })"
              >
                筛选
              </el-button>
              <el-button
                v-if="isAdmin"
                size="small"
                :icon="Edit"
                plain
                @click="emit('rename-category', row)"
              >
                重命名
              </el-button>
              <el-button
                v-if="isAdmin"
                size="small"
                type="danger"
                :icon="Delete"
                plain
                @click="emit('delete-category', row)"
              >
                删除
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-card>

      <el-card class="surface-card" shadow="never">
        <template #header>
          <div class="card-header-row">
            <div>
              <h3>知识标签（{{ tags.length }}）</h3>
              <p class="card-header-sub">描述知识主题与特点，一条知识可关联多个标签</p>
            </div>
            <el-tag v-if="!isAdmin" size="small" type="info" effect="plain">只读浏览</el-tag>
          </div>
        </template>

        <form v-if="isAdmin" class="inline-add-bar" @submit.prevent="submitTag">
          <el-input v-model="newTagName" placeholder="输入新标签名称（如：RAG、MySQL、答辩）" clearable />
          <el-button type="primary" native-type="submit" :icon="Plus" :loading="isSubmitting">新增</el-button>
        </form>

        <el-table v-loading="isLoading" :data="tags" stripe border empty-text="暂无标签">
          <el-table-column prop="name" label="标签名称" min-width="140">
            <template #default="{ row }">
              <el-tag effect="plain">#{{ row.name }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="关联条目" width="95" align="center">
            <template #default="{ row }">
              <el-tag size="small" type="primary" effect="light">{{ row.entryCount }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" :width="isAdmin ? 235 : 105" align="right">
            <template #default="{ row }">
              <el-button
                size="small"
                :icon="Filter"
                plain
                @click="emit('filter-entries', { tagId: row.id })"
              >
                筛选
              </el-button>
              <el-button
                v-if="isAdmin"
                size="small"
                :icon="Edit"
                plain
                @click="emit('rename-tag', row)"
              >
                重命名
              </el-button>
              <el-button
                v-if="isAdmin"
                size="small"
                type="danger"
                :icon="Delete"
                plain
                @click="emit('delete-tag', row)"
              >
                删除
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-card>
    </div>
  </div>
</template>
