<script setup>
import { Refresh } from "@element-plus/icons-vue";

defineProps({
  currentUserId: { type: String, required: true },
  users: { type: Array, default: () => [] },
  isLoading: { type: Boolean, default: false },
  updatingUserId: { type: String, default: "" },
  error: { type: String, default: "" },
});

const emit = defineEmits(["refresh", "toggle-role", "toggle-status"]);
</script>

<template>
  <div class="page-stack">
    <el-card class="surface-card" shadow="never">
      <template #header>
        <div class="card-header-row">
          <div>
            <h3>系统用户管理（共 {{ users.length }} 人）</h3>
            <p class="card-header-sub">
              管理员可调整账号角色或启禁用账号；禁用后对应账号的旧 Token 会立即失效，且系统禁止禁用当前自身或移除最后一名管理员。
            </p>
          </div>
          <el-button :icon="Refresh" :loading="isLoading" @click="emit('refresh')">刷新列表</el-button>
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

      <el-table v-loading="isLoading" :data="users" stripe border empty-text="暂无用户记录">
        <el-table-column prop="username" label="用户名" min-width="160">
          <template #default="{ row }">
            <strong>{{ row.username }}</strong>
            <el-tag v-if="row.id === currentUserId" size="small" type="warning" effect="plain" style="margin-left: 8px;">
              当前登录
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="角色" width="120" align="center">
          <template #default="{ row }">
            <el-tag :type="row.role === 'ADMIN' ? 'success' : 'primary'" size="small" effect="light">
              {{ row.roleName }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="账号状态" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="row.enabled ? 'success' : 'danger'" size="small" effect="plain">
              {{ row.enabled ? "已启用" : "已禁用" }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="id" label="用户 ID" min-width="210" show-overflow-tooltip />
        <el-table-column prop="createdAtLabel" label="创建时间" width="145" />
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button
              size="small"
              plain
              :disabled="row.id === currentUserId"
              :loading="updatingUserId === row.id"
              @click="emit('toggle-role', row)"
            >
              {{ row.role === "ADMIN" ? "设为普通用户" : "设为管理员" }}
            </el-button>
            <el-button
              size="small"
              :type="row.enabled ? 'danger' : 'success'"
              plain
              :disabled="row.id === currentUserId"
              :loading="updatingUserId === row.id"
              @click="emit('toggle-status', row)"
            >
              {{ row.enabled ? "禁用" : "启用" }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>
