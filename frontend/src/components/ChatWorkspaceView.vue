<script setup>
import { computed } from "vue";
import { Upload, Search, MagicStick, Promotion, View, Delete } from "@element-plus/icons-vue";

const props = defineProps({
  isAdmin: { type: Boolean, default: false },
  documents: { type: Array, default: () => [] },
  knowledgeEntriesCount: { type: Number, default: 0 },
  isLoadingDocuments: { type: Boolean, default: false },
  isUploading: { type: Boolean, default: false },
  deletingDocumentId: { type: String, default: "" },
  uploadMessage: { type: String, default: "" },
  question: { type: String, default: "" },
  lastQuestion: { type: String, default: "" },
  chatAnswer: { type: String, default: "" },
  answerStatus: { type: String, default: "" },
  retrievalMode: { type: String, default: "" },
  chatCitations: { type: Array, default: () => [] },
  topK: { type: Number, default: 5 },
  isSending: { type: Boolean, default: false },
  isRetrieving: { type: Boolean, default: false },
  isVectorRetrieving: { type: Boolean, default: false },
});

const emit = defineEmits([
  "update:question",
  "update:topK",
  "upload-click",
  "open-document",
  "delete-document",
  "debug-keyword",
  "debug-vector",
  "send-question",
]);

const totalChunks = computed(() =>
  props.documents.reduce((sum, doc) => sum + (doc.chunkCount || 0), 0),
);

const questionModel = computed({
  get: () => props.question,
  set: (val) => emit("update:question", val),
});

const topKModel = computed({
  get: () => props.topK,
  set: (val) => emit("update:topK", val),
});
</script>

<template>
  <div class="chat-layout">
    <el-card class="surface-card" shadow="never">
      <template #header>
        <div class="card-header-row">
          <div>
            <h3>知识库速览</h3>
            <p class="card-header-sub">
              {{ documents.length }} 篇文档（{{ totalChunks }} chunks） · {{ knowledgeEntriesCount }} 条知识条目
            </p>
          </div>
          <el-button
            v-if="isAdmin"
            type="primary"
            size="small"
            :icon="Upload"
            :loading="isUploading"
            @click="emit('upload-click')"
          >
            上传文档
          </el-button>
          <el-tag v-else size="small" type="info" effect="plain">只读浏览</el-tag>
        </div>
      </template>

      <el-alert
        v-if="uploadMessage"
        :title="uploadMessage"
        type="info"
        :closable="false"
        style="margin-bottom: 10px;"
      />

      <div v-loading="isLoadingDocuments" class="chat-doc-list">
        <el-empty
          v-if="!documents.length && !isLoadingDocuments"
          :description="isAdmin ? '暂未上传文档，点击上方上传 TXT/MD' : '知识库暂无文档'"
          :image-size="56"
        />
        <article v-for="doc in documents" :key="doc.documentId" class="chat-doc-item">
          <div class="chat-doc-top">
            <strong :title="doc.fileName">{{ doc.fileName }}</strong>
            <el-tag size="small" effect="light">{{ doc.type }}</el-tag>
          </div>
          <div class="chat-doc-meta">
            {{ doc.updatedAt }} · {{ doc.charCount }} 字符 · {{ doc.chunkCount }} chunks
          </div>
          <div class="chat-doc-actions">
            <el-button size="small" :icon="View" plain @click="emit('open-document', doc)">
              chunks
            </el-button>
            <el-button
              v-if="isAdmin"
              size="small"
              type="danger"
              plain
              :icon="Delete"
              :loading="deletingDocumentId === doc.documentId"
              @click="emit('delete-document', doc)"
            >
              删除
            </el-button>
          </div>
        </article>
      </div>
    </el-card>

    <el-card class="surface-card" shadow="never">
      <template #header>
        <div class="card-header-row">
          <div>
            <h3>RAG 智能问答</h3>
            <p class="card-header-sub">同时检索上传文档与知识条目，支持关键词与向量检索调试</p>
          </div>
          <div class="rag-controls-bar">
            <div class="topk-control">
              <span>调试 Top-K</span>
              <el-slider v-model="topKModel" :min="1" :max="10" style="width: 110px;" />
              <el-tag size="small" type="primary" effect="plain">{{ topKModel }}</el-tag>
            </div>
            <el-tag size="small" type="success" effect="light">问答主链路：关键词检索</el-tag>
          </div>
        </div>
      </template>

      <div class="chat-thread">
        <div class="question-bubble">{{ lastQuestion }}</div>

        <div v-loading="isSending || isRetrieving || isVectorRetrieving" class="answer-box">
          <div class="answer-box-head">
            <strong>AI 回答 / 检索结果</strong>
            <el-tag size="small" type="info" effect="light">{{ answerStatus }}</el-tag>
          </div>

          <p class="answer-text">{{ chatAnswer }}</p>

          <div class="citations-section">
            <div class="card-header-row">
              <strong>引用来源</strong>
              <el-tag size="small" effect="plain">{{ retrievalMode }}</el-tag>
            </div>
            <el-empty
              v-if="!chatCitations.length"
              description="当前暂未绑定知识库引用，上传文档或新建知识条目后检索将显示来源"
              :image-size="52"
            />
            <div
              v-for="(citation, idx) in chatCitations"
              :key="`${citation.chunkId ?? citation.fileName}-${citation.chunkIndex}-${idx}`"
              class="citation-card"
              :class="{ vector: citation.mode === 'vector' }"
            >
              <div class="citation-head">
                <strong>{{ citation.fileName }} #chunk-{{ citation.chunkIndex }}</strong>
                <el-tag :type="citation.mode === 'vector' ? 'primary' : 'success'" size="small" effect="light">
                  score {{ citation.score }}
                </el-tag>
              </div>
              <div class="citation-preview">{{ citation.preview }}</div>
            </div>
          </div>
        </div>
      </div>

      <form class="chat-composer" @submit.prevent="emit('send-question')">
        <el-input
          v-model="questionModel"
          class="chat-composer-input"
          placeholder="输入你想问知识库的问题，例如：RAG 的核心流程是什么？"
          clearable
          size="large"
        />
        <el-button
          :icon="Search"
          size="large"
          :loading="isRetrieving"
          :disabled="isVectorRetrieving || isSending"
          @click="emit('debug-keyword')"
        >
          只检索
        </el-button>
        <el-button
          :icon="MagicStick"
          size="large"
          type="primary"
          plain
          :loading="isVectorRetrieving"
          :disabled="isRetrieving || isSending"
          @click="emit('debug-vector')"
        >
          向量检索
        </el-button>
        <el-button
          type="primary"
          size="large"
          native-type="submit"
          :icon="Promotion"
          :loading="isSending"
          :disabled="isRetrieving || isVectorRetrieving"
        >
          发送
        </el-button>
      </form>
    </el-card>
  </div>
</template>
