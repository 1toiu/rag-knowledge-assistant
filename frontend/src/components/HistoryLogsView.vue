<script setup>
import { ref } from "vue";
import { Refresh, Delete, View } from "@element-plus/icons-vue";

defineProps({
  username: { type: String, required: true },
  chatHistory: { type: Array, default: () => [] },
  retrievalRecords: { type: Array, default: () => [] },
  isLoadingHistory: { type: Boolean, default: false },
  isClearingHistory: { type: Boolean, default: false },
  historyError: { type: String, default: "" },
});

const emit = defineEmits(["refresh-history", "clear-history", "open-history", "clear-records"]);

const activeTab = ref("history");
</script>

<template>
  <div class="page-stack">
    <el-card class="surface-card" shadow="never">
      <el-tabs v-model="activeTab">
        <el-tab-pane :label="`我的问答历史（${chatHistory.length}）`" name="history">
          <div class="card-header-row" style="margin-bottom: 14px;">
            <p class="card-header-sub">
              当前账号（{{ username }}）的持久化问答记录，各用户之间完全隔离；点击「回看」可在问答页还原回答与引用快照。
            </p>
            <div style="display: flex; gap: 8px;">
              <el-button :icon="Refresh" :loading="isLoadingHistory" @click="emit('refresh-history')">刷新</el-button>
              <el-button
                type="danger"
                plain
                :icon="Delete"
                :loading="isClearingHistory"
                :disabled="!chatHistory.length"
                @click="emit('clear-history')"
              >
                清空历史
              </el-button>
            </div>
          </div>

          <el-alert
            v-if="historyError"
            :title="historyError"
            type="error"
            :closable="false"
            show-icon
            style="margin-bottom: 14px;"
          />

          <el-table
            v-loading="isLoadingHistory"
            :data="chatHistory"
            stripe
            border
            empty-text="暂无问答历史。完成一次智能问答后将自动保存记录。"
          >
            <el-table-column prop="question" label="提问内容" min-width="200" show-overflow-tooltip>
              <template #default="{ row }">
                <strong>{{ row.question }}</strong>
              </template>
            </el-table-column>
            <el-table-column prop="answer" label="回答摘要" min-width="260" show-overflow-tooltip />
            <el-table-column prop="model" label="模型" width="150">
              <template #default="{ row }">
                <el-tag size="small" effect="plain">{{ row.model }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="引用数" width="90" align="center">
              <template #default="{ row }">
                <el-tag size="small" type="success" effect="light">{{ row.citationCount }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="createdAtLabel" label="时间" width="140" />
            <el-table-column label="操作" width="110" fixed="right" align="center">
              <template #default="{ row }">
                <el-button size="small" type="primary" plain :icon="View" @click="emit('open-history', row)">
                  回看
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane :label="`本次检索对比记录（${retrievalRecords.length}）`" name="records">
          <div class="card-header-row" style="margin-bottom: 14px;">
            <p class="card-header-sub">
              在智能问答页点击「只检索」或「向量检索」后会在此保留本次会话的对比记录，便于演示与实验分析。
            </p>
            <el-button
              :icon="Delete"
              plain
              :disabled="!retrievalRecords.length"
              @click="emit('clear-records')"
            >
              清空记录
            </el-button>
          </div>

          <el-table
            :data="retrievalRecords"
            stripe
            border
            empty-text="暂无调试记录，请先在智能问答页执行关键词或向量检索。"
          >
            <el-table-column label="方式" width="110" align="center">
              <template #default="{ row }">
                <el-tag :type="row.type === '向量' ? 'primary' : 'success'" size="small" effect="light">
                  {{ row.type }}检索
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="query" label="检索问题" min-width="220" show-overflow-tooltip />
            <el-table-column prop="matchedCount" label="命中数" width="90" align="center" />
            <el-table-column prop="topFileName" label="首位命中来源" min-width="190" show-overflow-tooltip />
            <el-table-column prop="topScore" label="最高分数" width="100" align="center" />
            <el-table-column label="向量维度" width="100" align="center">
              <template #default="{ row }">{{ row.dimension || "-" }}</template>
            </el-table-column>
            <el-table-column prop="createdAt" label="时间" width="140" />
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>
