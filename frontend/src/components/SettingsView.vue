<script setup>
import { ref } from "vue";
import { Lock } from "@element-plus/icons-vue";

defineProps({
  currentUser: { type: Object, required: true },
  isAdmin: { type: Boolean, default: false },
  apiBaseUrl: { type: String, default: "" },
  statusLabel: { type: String, default: "" },
  backendMessage: { type: String, default: "" },
  chatModel: { type: String, default: "" },
  isChangingPassword: { type: Boolean, default: false },
});

const emit = defineEmits(["change-password"]);

const oldPassword = ref("");
const newPassword = ref("");
const confirmNewPassword = ref("");
const formError = ref("");

function submitPassword() {
  formError.value = "";
  if (!oldPassword.value || !newPassword.value) {
    formError.value = "请填写原密码和新密码。";
    return;
  }
  if (newPassword.value.length < 6) {
    formError.value = "新密码长度至少 6 位。";
    return;
  }
  if (newPassword.value !== confirmNewPassword.value) {
    formError.value = "两次输入的新密码不一致。";
    return;
  }

  emit("change-password", {
    oldPassword: oldPassword.value,
    newPassword: newPassword.value,
    onSuccess: () => {
      oldPassword.value = "";
      newPassword.value = "";
      confirmNewPassword.value = "";
    },
    onError: (msg) => {
      formError.value = msg;
    },
  });
}
</script>

<template>
  <div class="two-col-grid">
    <el-card class="surface-card" shadow="never">
      <template #header>
        <div class="card-header-row">
          <div>
            <h3>账号安全与修改密码</h3>
            <p class="card-header-sub">密码采用 PBKDF2WithHmacSHA256 加随机盐哈希存储</p>
          </div>
          <el-tag :type="isAdmin ? 'success' : 'primary'" size="small">{{ currentUser.roleName }}</el-tag>
        </div>
      </template>

      <el-descriptions :column="1" border size="small" style="margin-bottom: 18px;">
        <el-descriptions-item label="当前账号">{{ currentUser.username }}</el-descriptions-item>
        <el-descriptions-item label="权限范围">
          {{ isAdmin ? "文档上传/删除、知识条目与分类标签维护、用户管理、智能问答" : "知识条目与文档浏览、检索对比、智能问答与个人历史" }}
        </el-descriptions-item>
      </el-descriptions>

      <el-form label-position="top" @submit.prevent="submitPassword">
        <el-form-item label="原密码">
          <el-input v-model="oldPassword" type="password" show-password :prefix-icon="Lock" autocomplete="current-password" />
        </el-form-item>
        <el-form-item label="新密码（至少 6 位）">
          <el-input v-model="newPassword" type="password" show-password :prefix-icon="Lock" autocomplete="new-password" />
        </el-form-item>
        <el-form-item label="确认新密码">
          <el-input v-model="confirmNewPassword" type="password" show-password :prefix-icon="Lock" autocomplete="new-password" />
        </el-form-item>

        <el-alert
          v-if="formError"
          :title="formError"
          type="error"
          :closable="false"
          show-icon
          style="margin-bottom: 14px;"
        />

        <el-button type="primary" native-type="submit" :loading="isChangingPassword">
          保存新密码
        </el-button>
      </el-form>
    </el-card>

    <el-card class="surface-card" shadow="never">
      <template #header>
        <div class="card-header-row">
          <div>
            <h3>系统运行配置概览</h3>
            <p class="card-header-sub">前后端分离架构 · Spring Boot 3.3 + Vue 3 + Element Plus</p>
          </div>
        </div>
      </template>

      <el-descriptions :column="1" border size="small">
        <el-descriptions-item label="后端地址">
          {{ apiBaseUrl || "Vite 代理 → http://127.0.0.1:8080" }}
        </el-descriptions-item>
        <el-descriptions-item label="后端状态">{{ statusLabel }} · {{ backendMessage }}</el-descriptions-item>
        <el-descriptions-item label="认证与鉴权">HMAC-SHA256 Bearer Token + 后端 HandlerInterceptor 角色校验</el-descriptions-item>
        <el-descriptions-item label="当前大模型">{{ chatModel }}（DEEPSEEK_API_KEY 环境变量注入）</el-descriptions-item>
        <el-descriptions-item label="向量服务">Python Embedding Service · http://127.0.0.1:8001</el-descriptions-item>
        <el-descriptions-item label="数据库方案">本地测试 H2 / 正式运行 MySQL 8.1（Profile 切换，共 11 张表）</el-descriptions-item>
        <el-descriptions-item label="核心数据表">
          documents、document_chunks、chat_history、chat_history_citations、users、roles、user_roles、categories、tags、knowledge_entries、knowledge_entry_tags
        </el-descriptions-item>
      </el-descriptions>
    </el-card>
  </div>
</template>
