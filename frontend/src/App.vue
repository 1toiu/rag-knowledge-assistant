<script setup>
import { computed, onMounted, ref } from "vue";

const apiBaseUrl = "http://127.0.0.1:8080";

const backendStatus = ref("checking");
const backendMessage = ref("正在连接后端服务");
const chatModel = ref("deepseek-v4-flash");
const question = ref("用三句话解释 RAG 的核心流程。");
const lastQuestion = ref("总结一下知识库里的主要内容。");
const chatAnswer = ref("这里会展示后端返回的回答。点击发送后会用真实响应替换这段内容。");
const answerStatus = ref("等待提问");
const chatCitations = ref([]);
const isSending = ref(false);
const isRetrieving = ref(false);
const isVectorRetrieving = ref(false);
const fileInputRef = ref(null);
const isUploading = ref(false);
const isLoadingDocuments = ref(false);
const deletingDocumentId = ref("");
const uploadMessage = ref("支持 TXT、MD、Markdown，单个文件不超过 5MB");
const documents = ref([]);
const retrievalMode = ref("关键词检索");
const activePage = ref("智能问答");
const retrievalRecords = ref([]);

const navItems = ["知识库", "智能问答", "检索记录", "系统设置"];

const statusLabel = computed(() => {
  if (backendStatus.value === "online") return "后端在线";
  if (backendStatus.value === "offline") return "后端离线";
  return "检查中";
});

const totalChunks = computed(() =>
  documents.value.reduce((sum, document) => sum + document.chunkCount, 0),
);

const totalCharacters = computed(() =>
  documents.value.reduce((sum, document) => sum + document.charCount, 0),
);

const latestDocument = computed(() => documents.value[0]);

function formatTime(value) {
  if (!value) return "未知时间";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "未知时间";
  return date.toLocaleString("zh-CN", {
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
  });
}

function normalizeDocument(document) {
  return {
    ...document,
    type: document.extension?.toUpperCase() || "DOC",
    updatedAt: formatTime(document.uploadedAt),
  };
}

function addRetrievalRecord(type, query, matches, extra = {}) {
  retrievalRecords.value.unshift({
    id: `${Date.now()}-${Math.random().toString(16).slice(2)}`,
    type,
    query,
    matchedCount: matches.length,
    topFileName: matches[0]?.fileName || "未命中",
    topScore: matches[0]?.score ?? "-",
    createdAt: formatTime(new Date().toISOString()),
    ...extra,
  });
  retrievalRecords.value = retrievalRecords.value.slice(0, 12);
}

async function checkBackendHealth() {
  backendStatus.value = "checking";
  backendMessage.value = "正在连接后端服务";

  try {
    const response = await fetch(`${apiBaseUrl}/api/health`);
    if (!response.ok) throw new Error(`HTTP ${response.status}`);

    const result = await response.json();
    backendStatus.value = result?.data?.status === "UP" ? "online" : "offline";
    backendMessage.value = `${result?.data?.service ?? "backend"} · ${result?.data?.status ?? "UNKNOWN"}`;
  } catch (error) {
    backendStatus.value = "offline";
    backendMessage.value = error instanceof Error ? error.message : "连接失败";
  }
}

async function loadDocuments() {
  isLoadingDocuments.value = true;

  try {
    const response = await fetch(`${apiBaseUrl}/api/documents`);
    const result = await response.json();
    if (!response.ok || result?.success === false) {
      throw new Error(result?.message || `HTTP ${response.status}`);
    }

    documents.value = (result?.data || []).map(normalizeDocument);
  } catch (error) {
    uploadMessage.value = error instanceof Error ? `加载文档失败：${error.message}` : "加载文档失败";
  } finally {
    isLoadingDocuments.value = false;
  }
}

async function sendQuestion() {
  const trimmedQuestion = question.value.trim();
  if (!trimmedQuestion || isSending.value) return;

  isSending.value = true;
  lastQuestion.value = trimmedQuestion;
  answerStatus.value = "正在生成回答";
  chatAnswer.value = "后端正在请求大模型，请稍等...";
  chatCitations.value = [];

  try {
    const response = await fetch(`${apiBaseUrl}/api/chat`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        question: trimmedQuestion,
        model: chatModel.value,
        temperature: 0.3,
        maxTokens: 512,
      }),
    });

    const result = await response.json();
    if (!response.ok || result?.success === false) {
      throw new Error(result?.message || `HTTP ${response.status}`);
    }

    chatAnswer.value = result?.data?.answer || "后端没有返回回答内容";
    chatCitations.value = result?.data?.citations || [];
    retrievalMode.value = "RAG 回答";
    answerStatus.value = `回答完成 · ${result?.data?.model ?? chatModel.value}`;
  } catch (error) {
    chatAnswer.value = error instanceof Error ? `请求失败：${error.message}` : "请求失败";
    chatCitations.value = [];
    answerStatus.value = "生成失败";
  } finally {
    isSending.value = false;
  }
}

async function debugRetrieval() {
  const trimmedQuestion = question.value.trim();
  if (!trimmedQuestion || isRetrieving.value) return;

  isRetrieving.value = true;
  retrievalMode.value = "关键词检索";
  lastQuestion.value = trimmedQuestion;
  answerStatus.value = "正在检索知识库";
  chatAnswer.value = "正在从已上传文档的 chunks 中查找相关片段，不会调用 DeepSeek。";
  chatCitations.value = [];

  try {
    const response = await fetch(`${apiBaseUrl}/api/retrieval/debug`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ question: trimmedQuestion, topK: 3 }),
    });

    const result = await response.json();
    if (!response.ok || result?.success === false) {
      throw new Error(result?.message || `HTTP ${response.status}`);
    }

    const matches = result?.data?.matches || [];
    chatCitations.value = matches.map((match) => ({
      documentId: match.documentId,
      chunkId: match.chunkId,
      fileName: match.fileName,
      chunkIndex: match.chunkIndex,
      score: match.score,
      preview: match.content,
    }));
    addRetrievalRecord("关键词", trimmedQuestion, chatCitations.value);
    answerStatus.value = `检索完成 · 命中 ${result?.data?.matchedCount ?? matches.length} 个 chunk`;
    chatAnswer.value = matches.length
      ? "下面是本次关键词检索命中的知识库片段。若这些片段和问题相关，再调用大模型回答才更可靠。"
      : "没有命中相关 chunk。可以换一种问法，或上传包含相关内容的文档。";
  } catch (error) {
    chatAnswer.value = error instanceof Error ? `检索失败：${error.message}` : "检索失败";
    chatCitations.value = [];
    answerStatus.value = "检索失败";
  } finally {
    isRetrieving.value = false;
  }
}

async function debugVectorRetrieval() {
  const trimmedQuestion = question.value.trim();
  if (!trimmedQuestion || isVectorRetrieving.value) return;

  isVectorRetrieving.value = true;
  retrievalMode.value = "向量检索";
  lastQuestion.value = trimmedQuestion;
  answerStatus.value = "正在调用 Python embedding 服务";
  chatAnswer.value = "正在把问题和 chunks 转成向量，并用余弦相似度计算 Top-K。不会调用 DeepSeek。";
  chatCitations.value = [];

  try {
    const response = await fetch(`${apiBaseUrl}/api/retrieval/vector-debug`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ question: trimmedQuestion, topK: 3 }),
    });

    const result = await response.json();
    if (!response.ok || result?.success === false) {
      throw new Error(result?.message || `HTTP ${response.status}`);
    }

    const matches = result?.data?.matches || [];
    chatCitations.value = matches.map((match) => ({
      documentId: match.documentId,
      chunkId: match.chunkId,
      fileName: match.fileName,
      chunkIndex: match.chunkIndex,
      score: match.score,
      preview: match.content,
      mode: "vector",
    }));
    addRetrievalRecord("向量", trimmedQuestion, chatCitations.value, {
      scannedChunkCount: result?.data?.scannedChunkCount,
      dimension: result?.data?.dimension,
    });
    answerStatus.value = `向量检索完成 · 扫描 ${result?.data?.scannedChunkCount ?? 0} 个 chunk · 维度 ${result?.data?.dimension ?? "-"}`;
    chatAnswer.value = matches.length
      ? "下面是向量检索命中的片段。score 是问题向量和 chunk 向量的余弦相似度，越接近 1 表示越相似。"
      : "向量检索没有返回结果。请确认已上传文档，并且 Python embedding 服务正在运行。";
  } catch (error) {
    chatAnswer.value = error instanceof Error ? `向量检索失败：${error.message}` : "向量检索失败";
    chatCitations.value = [];
    answerStatus.value = "向量检索失败";
  } finally {
    isVectorRetrieving.value = false;
  }
}

function openFilePicker() {
  fileInputRef.value?.click();
}

async function uploadDocument(event) {
  const file = event.target.files?.[0];
  if (!file || isUploading.value) return;

  isUploading.value = true;
  uploadMessage.value = `正在上传 ${file.name}`;

  try {
    const formData = new FormData();
    formData.append("file", file);

    const response = await fetch(`${apiBaseUrl}/api/documents/upload`, {
      method: "POST",
      body: formData,
    });

    const result = await response.json();
    if (!response.ok || result?.success === false) {
      throw new Error(result?.message || `HTTP ${response.status}`);
    }

    const uploaded = result.data;
    uploadMessage.value = `${uploaded.fileName} 解析成功，${uploaded.charCount} 个字符，切分为 ${uploaded.chunkCount} 个 chunk。预览：${uploaded.preview}`;
    await loadDocuments();
  } catch (error) {
    uploadMessage.value = error instanceof Error ? `上传失败：${error.message}` : "上传失败";
  } finally {
    isUploading.value = false;
    event.target.value = "";
  }
}

async function deleteDocument(document) {
  if (deletingDocumentId.value) return;

  const confirmed = window.confirm(`确定删除《${document.fileName}》吗？对应 chunks 也会一起删除。`);
  if (!confirmed) return;

  deletingDocumentId.value = document.documentId;

  try {
    const response = await fetch(`${apiBaseUrl}/api/documents/${document.documentId}`, {
      method: "DELETE",
    });
    const result = await response.json();
    if (!response.ok || result?.success === false) {
      throw new Error(result?.message || `HTTP ${response.status}`);
    }

    documents.value = documents.value.filter((item) => item.documentId !== document.documentId);
    uploadMessage.value = `已删除 ${document.fileName}`;
  } catch (error) {
    uploadMessage.value = error instanceof Error ? `删除失败：${error.message}` : "删除失败";
  } finally {
    deletingDocumentId.value = "";
  }
}

onMounted(() => {
  checkBackendHealth();
  loadDocuments();
});
</script>

<template>
  <div class="app-shell">
    <aside class="sidebar">
      <div class="brand">
        <div class="brand-mark">智</div>
        <div>
          <strong>智库问答</strong>
          <span>RAG Knowledge</span>
        </div>
      </div>

      <nav class="nav-list" aria-label="主导航">
        <button
          v-for="item in navItems"
          :key="item"
          class="nav-item"
          :class="{ active: item === activePage }"
          type="button"
          @click="activePage = item"
        >
          <span class="nav-dot"></span>
          {{ item }}
        </button>
      </nav>

      <div class="sidebar-footer">
        <span>知识库状态</span>
        <strong>{{ totalChunks }} 个 chunks</strong>
      </div>
    </aside>

    <main class="workspace">
      <header class="topbar">
        <div class="search-box">
          <span>⌕</span>
          <input value="搜索文档、问题或引用来源" aria-label="搜索" />
        </div>
        <div class="backend-health" :class="backendStatus">
          <span class="health-dot"></span>
          <div>
            <strong>{{ statusLabel }}</strong>
            <small>{{ backendMessage }}</small>
          </div>
          <button type="button" @click="checkBackendHealth">刷新</button>
        </div>
        <select v-model="chatModel" aria-label="模型选择">
          <option value="deepseek-v4-flash">DeepSeek V4 Flash</option>
          <option value="deepseek-v4-pro">DeepSeek V4 Pro</option>
          <option value="deepseek-chat">DeepSeek Chat</option>
        </select>
        <div class="avatar" aria-label="用户">YX</div>
      </header>

      <section v-if="activePage === '智能问答'" class="content-grid">
        <section class="panel knowledge-panel">
          <div class="panel-heading">
            <div>
              <p class="eyebrow">Knowledge Base</p>
              <h1>文档管理</h1>
            </div>
            <div class="upload-actions">
              <button
                class="primary-button"
                type="button"
                :disabled="isUploading"
                @click="openFilePicker"
              >
                {{ isUploading ? "上传中" : "上传文档" }}
              </button>
              <input
                ref="fileInputRef"
                class="file-input"
                type="file"
                accept=".txt,.md,.markdown"
                @change="uploadDocument"
              />
            </div>
          </div>

          <div class="upload-message">{{ uploadMessage }}</div>

          <div class="metrics">
            <div>
              <span>文档数</span>
              <strong>{{ documents.length }}</strong>
            </div>
            <div>
              <span>chunks</span>
              <strong>{{ totalChunks }}</strong>
            </div>
            <div>
              <span>总字符</span>
              <strong>{{ totalCharacters }}</strong>
            </div>
          </div>

          <div class="document-list">
            <div v-if="isLoadingDocuments" class="document-empty">正在加载文档列表...</div>
            <div v-else-if="!documents.length" class="document-empty">
              还没有文档。先上传一个 Markdown 或 TXT 文件。
            </div>
            <article
              v-for="doc in documents"
              v-else
              :key="doc.documentId"
              class="document-row"
            >
              <div class="file-type" :class="doc.extension">{{ doc.type }}</div>
              <div class="file-main">
                <strong>{{ doc.fileName }}</strong>
                <span>{{ doc.updatedAt }} · {{ doc.charCount }} 字符 · {{ doc.chunkCount }} chunks</span>
                <small>{{ doc.preview }}</small>
              </div>
              <div class="document-actions">
                <span class="status">已解析</span>
                <button
                  type="button"
                  class="danger-button"
                  :disabled="deletingDocumentId === doc.documentId"
                  @click="deleteDocument(doc)"
                >
                  {{ deletingDocumentId === doc.documentId ? "删除中" : "删除" }}
                </button>
              </div>
            </article>
          </div>
        </section>

        <section class="panel qa-panel">
          <div class="panel-heading compact">
            <div>
              <p class="eyebrow">RAG Chat</p>
              <h2>智能问答</h2>
            </div>
            <div class="rag-controls">
              <label>
                Top-K
                <input type="range" min="1" max="10" value="5" />
                <strong>5</strong>
              </label>
              <button class="toggle active" aria-pressed="true" type="button">
                <span></span>
                重排启用
              </button>
            </div>
          </div>

          <div class="chat-thread">
            <div class="message user-message">
              {{ lastQuestion }}
            </div>

            <article class="answer-card">
              <div class="answer-header">
                <strong>AI 回答</strong>
                <span>{{ answerStatus }}</span>
              </div>

              <p class="answer-text">{{ chatAnswer }}</p>

              <div class="sources">
                <div class="source-title">
                  引用来源
                  <span>{{ retrievalMode }}</span>
                </div>
                <div v-if="!chatCitations.length" class="source-empty">
                  当前回答暂未绑定知识库引用，上传文档并检索后会展示真实来源。
                </div>
                <div
                  v-for="citation in chatCitations"
                  :key="`${citation.chunkId ?? citation.fileName}-${citation.chunkIndex}`"
                  class="source-item"
                  :class="{ vector: citation.mode === 'vector' }"
                >
                  <strong>{{ citation.fileName }} #chunk-{{ citation.chunkIndex }}</strong>
                  <span>{{ citation.preview }}</span>
                  <em>score {{ citation.score }}</em>
                </div>
              </div>
            </article>
          </div>

          <form class="chat-input" @submit.prevent="sendQuestion">
            <input v-model="question" aria-label="输入问题" />
            <button
              type="button"
              class="secondary-button"
              :disabled="isRetrieving || isVectorRetrieving || isSending"
              @click="debugRetrieval"
            >
              {{ isRetrieving ? "检索中" : "只检索" }}
            </button>
            <button
              type="button"
              class="secondary-button vector-button"
              :disabled="isRetrieving || isVectorRetrieving || isSending"
              @click="debugVectorRetrieval"
            >
              {{ isVectorRetrieving ? "向量中" : "向量检索" }}
            </button>
            <button type="submit" class="primary-button" :disabled="isSending">
              {{ isSending ? "发送中" : "发送" }}
            </button>
          </form>
        </section>
      </section>

      <section v-else-if="activePage === '知识库'" class="page-content">
        <div class="page-hero">
          <p class="eyebrow">Knowledge Base</p>
          <h1>知识库</h1>
          <span>管理上传文档、查看 chunk 规模，并验证 MySQL 持久化结果。</span>
        </div>

        <div class="summary-grid">
          <div>
            <span>文档总数</span>
            <strong>{{ documents.length }}</strong>
          </div>
          <div>
            <span>chunk 总数</span>
            <strong>{{ totalChunks }}</strong>
          </div>
          <div>
            <span>字符总量</span>
            <strong>{{ totalCharacters }}</strong>
          </div>
          <div>
            <span>最新文档</span>
            <strong>{{ latestDocument?.fileName || "暂无" }}</strong>
          </div>
        </div>

        <section class="panel page-panel">
          <div class="panel-heading">
            <div>
              <p class="eyebrow">Documents</p>
              <h2>文档清单</h2>
            </div>
            <button class="primary-button" type="button" @click="openFilePicker">上传文档</button>
          </div>
          <div class="document-list">
            <div v-if="!documents.length" class="document-empty">暂无文档。</div>
            <article v-for="doc in documents" v-else :key="doc.documentId" class="document-row wide">
              <div class="file-type" :class="doc.extension">{{ doc.type }}</div>
              <div class="file-main">
                <strong>{{ doc.fileName }}</strong>
                <span>ID {{ doc.documentId }}</span>
                <small>{{ doc.preview }}</small>
              </div>
              <div class="document-meta">
                <span>{{ doc.updatedAt }}</span>
                <strong>{{ doc.chunkCount }} chunks</strong>
              </div>
            </article>
          </div>
        </section>
      </section>

      <section v-else-if="activePage === '检索记录'" class="page-content">
        <div class="page-hero">
          <p class="eyebrow">Retrieval Logs</p>
          <h1>检索记录</h1>
          <span>记录本次页面会话中的关键词检索和向量检索，方便对比命中效果。</span>
        </div>

        <section class="panel page-panel">
          <div class="panel-heading">
            <div>
              <p class="eyebrow">Debug History</p>
              <h2>本次调试记录</h2>
            </div>
            <button class="secondary-button" type="button" @click="retrievalRecords = []">清空记录</button>
          </div>
          <div class="record-list">
            <div v-if="!retrievalRecords.length" class="document-empty">
              暂无记录。回到智能问答页点击“只检索”或“向量检索”后，这里会出现记录。
            </div>
            <article v-for="record in retrievalRecords" v-else :key="record.id" class="record-row">
              <div>
                <strong>{{ record.type }}检索</strong>
                <span>{{ record.createdAt }}</span>
              </div>
              <p>{{ record.query }}</p>
              <div class="record-stats">
                <span>命中 {{ record.matchedCount }}</span>
                <span>Top {{ record.topFileName }}</span>
                <span>score {{ record.topScore }}</span>
                <span v-if="record.dimension">维度 {{ record.dimension }}</span>
              </div>
            </article>
          </div>
        </section>
      </section>

      <section v-else class="page-content">
        <div class="page-hero">
          <p class="eyebrow">Settings</p>
          <h1>系统设置</h1>
          <span>展示当前项目运行配置，便于面试时解释服务拆分、环境变量和部署方式。</span>
        </div>

        <div class="settings-grid">
          <section class="panel settings-panel">
            <p class="eyebrow">Backend</p>
            <h2>后端服务</h2>
            <dl>
              <dt>Base URL</dt>
              <dd>{{ apiBaseUrl }}</dd>
              <dt>状态</dt>
              <dd>{{ statusLabel }} · {{ backendMessage }}</dd>
              <dt>核心接口</dt>
              <dd>/api/documents、/api/chat、/api/retrieval/vector-debug</dd>
            </dl>
          </section>

          <section class="panel settings-panel">
            <p class="eyebrow">Model</p>
            <h2>模型服务</h2>
            <dl>
              <dt>LLM</dt>
              <dd>{{ chatModel }}</dd>
              <dt>Embedding</dt>
              <dd>Python service · http://127.0.0.1:8001</dd>
              <dt>密钥管理</dt>
              <dd>DEEPSEEK_API_KEY 通过环境变量注入</dd>
            </dl>
          </section>

          <section class="panel settings-panel">
            <p class="eyebrow">Database</p>
            <h2>数据库</h2>
            <dl>
              <dt>本地开发</dt>
              <dd>H2 file database</dd>
              <dt>面试展示</dt>
              <dd>MySQL profile · rag_knowledge</dd>
              <dt>核心表</dt>
              <dd>documents、document_chunks</dd>
            </dl>
          </section>

          <section class="panel settings-panel">
            <p class="eyebrow">Deploy</p>
            <h2>部署说明</h2>
            <dl>
              <dt>演示方案</dt>
              <dd>Cloudflare Tunnel 暴露本地服务</dd>
              <dt>生产式方案</dt>
              <dd>Linux + Nginx + Spring Boot Jar + Python 服务 + MySQL</dd>
              <dt>Nginx 职责</dt>
              <dd>托管前端 dist，反向代理 /api 到后端</dd>
            </dl>
          </section>
        </div>
      </section>
    </main>
  </div>
</template>
