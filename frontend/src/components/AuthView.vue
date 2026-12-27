<script setup>
import { ref } from "vue";
import { Refresh, Lock, User } from "@element-plus/icons-vue";

const props = defineProps({
  backendStatus: { type: String, required: true },
  backendMessage: { type: String, required: true },
  isCheckingAuth: { type: Boolean, default: false },
  isSubmitting: { type: Boolean, default: false },
  authError: { type: String, default: "" },
  authNotice: { type: String, default: "" },
});

const emit = defineEmits(["submit-auth", "check-health", "clear-error"]);

const authMode = ref("login");
const username = ref("");
const password = ref("");
const confirmPassword = ref("");

function fillDemo(u, p) {
  authMode.value = "login";
  username.value = u;
  password.value = p;
  emit("clear-error");
}

function handleTabChange() {
  emit("clear-error");
}

function handleSubmit() {
  emit("submit-auth", {
    mode: authMode.value,
    username: username.value.trim(),
    password: password.value,
    confirmPassword: confirmPassword.value,
  });
}
</script>

<template>
  <div class="auth-shell">
    <div class="auth-grid">
      <section class="auth-hero-card">
        <div>
          <el-tag type="success" effect="light" round>Spring Boot + Vue 3 + Element Plus</el-tag>
          <h1>智库问答</h1>
          <p class="auth-hero-desc">
            面向本地私有资料的知识库检索增强生成（RAG）问答系统。支持文档解析切分、结构化知识条目维护、分类标签筛选、可溯源智能问答与多角色权限控制。
          </p>

          <div class="auth-feature-list">
            <div class="auth-feature-item">
              <el-tag type="primary" effect="plain" size="small">RAG</el-tag>
              <div>
                <strong>可溯源智能问答</strong>
                <span>先检索 Top-K 知识片段再调用 DeepSeek 生成回答，附带文件名与片段分数。</span>
              </div>
            </div>
            <div class="auth-feature-item">
              <el-tag type="success" effect="plain" size="small">知识</el-tag>
              <div>
                <strong>文档 + 知识条目双录入</strong>
                <span>支持 TXT/Markdown 导入与在线知识条目编辑，修改后实时同步可检索内容。</span>
              </div>
            </div>
            <div class="auth-feature-item">
              <el-tag type="warning" effect="plain" size="small">对比</el-tag>
              <div>
                <strong>关键词与向量检索调试</strong>
                <span>内置双检索调试与结果对比记录，不消耗模型额度即可排查召回质量。</span>
              </div>
            </div>
            <div class="auth-feature-item">
              <el-tag type="info" effect="plain" size="small">权限</el-tag>
              <div>
                <strong>角色分级与历史隔离</strong>
                <span>区分管理员与普通用户接口权限，每位用户的问答历史独立保存、互不干扰。</span>
              </div>
            </div>
          </div>
        </div>

        <el-text type="info" size="small">基于 Spring Boot 的知识库问答系统设计与实现 · 毕业设计演示端</el-text>
      </section>

      <el-card class="auth-panel-card" shadow="never">
        <div class="auth-card-top">
          <div class="brand-row">
            <span class="brand-mark">智</span>
            <div class="brand-text">
              <strong>欢迎使用智库问答</strong>
              <small>{{ backendMessage }}</small>
            </div>
          </div>
          <div style="display: flex; align-items: center; gap: 6px;">
            <el-tag
              :type="backendStatus === 'online' ? 'success' : backendStatus === 'offline' ? 'danger' : 'info'"
              size="small"
              effect="light"
            >
              {{ backendStatus === "online" ? "后端在线" : backendStatus === "offline" ? "后端离线" : "检查中" }}
            </el-tag>
            <el-button :icon="Refresh" size="small" circle title="刷新后端状态" @click="emit('check-health')" />
          </div>
        </div>

        <el-tabs v-model="authMode" stretch @tab-change="handleTabChange">
          <el-tab-pane label="账号登录" name="login" />
          <el-tab-pane label="用户注册" name="register" />
        </el-tabs>

        <div v-if="isCheckingAuth" style="padding: 20px 0;">
          <el-skeleton :rows="3" animated />
        </div>

        <el-form v-else label-position="top" @submit.prevent="handleSubmit">
          <el-form-item label="用户名">
            <el-input
              v-model="username"
              :prefix-icon="User"
              placeholder="请输入用户名（3-32位字母/数字/下划线）"
              autocomplete="username"
              clearable
            />
          </el-form-item>

          <el-form-item label="密码">
            <el-input
              v-model="password"
              type="password"
              show-password
              :prefix-icon="Lock"
              placeholder="请输入密码（至少 6 位）"
              :autocomplete="authMode === 'login' ? 'current-password' : 'new-password'"
            />
          </el-form-item>

          <el-form-item v-if="authMode === 'register'" label="确认密码">
            <el-input
              v-model="confirmPassword"
              type="password"
              show-password
              :prefix-icon="Lock"
              placeholder="请再次输入密码"
              autocomplete="new-password"
            />
          </el-form-item>

          <el-alert
            v-if="authNotice"
            :title="authNotice"
            type="success"
            :closable="false"
            show-icon
            style="margin-bottom: 14px;"
          />
          <el-alert
            v-if="authError"
            :title="authError"
            type="error"
            :closable="false"
            show-icon
            style="margin-bottom: 14px;"
          />

          <el-button
            type="primary"
            native-type="submit"
            :loading="isSubmitting"
            style="width: 100%;"
            size="large"
          >
            {{ authMode === "login" ? "登录进入系统" : "注册并登录" }}
          </el-button>
        </el-form>

        <div class="auth-demo-box">
          <div class="auth-demo-header">
            <strong>默认演示账号</strong>
            <span>一键填入用于权限对比演示</span>
          </div>
          <div class="auth-demo-actions">
            <el-button size="small" plain @click="fillDemo('admin', 'admin123')">
              管理员（admin / admin123）
            </el-button>
            <el-button size="small" plain @click="fillDemo('user', 'user123')">
              普通用户（user / user123）
            </el-button>
          </div>
        </div>
      </el-card>
    </div>
  </div>
</template>
