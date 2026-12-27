<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
import {
  HomeFilled,
  ChatDotRound,
  Document,
  Collection,
  PriceTag,
  Clock,
  User,
  Setting,
  Refresh,
  Search,
  SwitchButton,
  Expand,
  Fold,
} from "@element-plus/icons-vue";

import {
  apiBaseUrl,
  TOKEN_STORAGE_KEY,
  USER_STORAGE_KEY,
  createApiClient,
  formatTime,
  normalizeDocument,
  normalizeEntry,
} from "./api/client";

import AuthView from "./components/AuthView.vue";
import HomePortalView from "./components/HomePortalView.vue";
import ChatWorkspaceView from "./components/ChatWorkspaceView.vue";
import DocumentsView from "./components/DocumentsView.vue";
import KnowledgeEntriesView from "./components/KnowledgeEntriesView.vue";
import TaxonomyView from "./components/TaxonomyView.vue";
import HistoryLogsView from "./components/HistoryLogsView.vue";
import UsersView from "./components/UsersView.vue";
import SettingsView from "./components/SettingsView.vue";

const backendStatus = ref("checking");
const backendMessage = ref("正在连接后端服务");

const authToken = ref("");
const currentUser = ref(null);
const isCheckingAuth = ref(true);
const authError = ref("");
const authNotice = ref("");
const isSubmittingAuth = ref(false);

const activePage = ref("home");
const sidebarCollapsed = ref(false);
const isMobile = ref(false);
const mobileDrawerOpen = ref(false);
const headerSearchQuery = ref("");

const chatModel = ref("deepseek-v4-flash");
const question = ref("");
const lastQuestion = ref("总结一下知识库里的主要内容。");
const chatAnswer = ref("这里会展示后端返回的回答。点击发送后会用真实响应替换这段内容。");
const answerStatus = ref("等待提问");
const retrievalMode = ref("关键词检索");
const chatCitations = ref([]);
const topK = ref(5);
const isSending = ref(false);
const isRetrieving = ref(false);
const isVectorRetrieving = ref(false);

const fileInputRef = ref(null);
const isUploading = ref(false);
const isLoadingDocuments = ref(false);
const deletingDocumentId = ref("");
const uploadMessage = ref("支持 TXT、MD、Markdown，单个文件不超过 5MB");
const documents = ref([]);

const selectedDocument = ref(null);
const selectedDocumentChunks = ref([]);
const isLoadingDocumentDetails = ref(false);
const documentDetailsError = ref("");

const chunkDialogVisible = computed({
  get: () => Boolean(selectedDocument.value),
  set: (visible) => {
    if (!visible) {
      selectedDocument.value = null;
      selectedDocumentChunks.value = [];
      documentDetailsError.value = "";
    }
  },
});

const retrievalRecords = ref([]);
const chatHistory = ref([]);
const isLoadingHistory = ref(false);
const isClearingHistory = ref(false);
const historyError = ref("");

const categories = ref([]);
const tags = ref([]);
const isLoadingTaxonomy = ref(false);
const isSubmittingTaxonomy = ref(false);
const taxonomyError = ref("");

const knowledgeEntriesRef = ref(null);
const knowledgeEntries = ref([]);
const isLoadingEntries = ref(false);
const isSavingEntry = ref(false);
const deletingEntryId = ref("");
const entriesError = ref("");
const entryFilterKeyword = ref("");
const entryFilterCategoryId = ref("");
const entryFilterTagId = ref("");

const users = ref([]);
const isLoadingUsers = ref(false);
const updatingUserId = ref("");
const usersError = ref("");

const isChangingPassword = ref(false);

const isAdmin = computed(() => currentUser.value?.role === "ADMIN");

const navItems = computed(() => {
  const items = [
    { key: "home", label: "系统主页", description: "知识库概览与快捷入口", icon: HomeFilled },
    { key: "chat", label: "智能问答", description: "围绕文档与知识条目进行 RAG 检索与问答", icon: ChatDotRound },
    { key: "entries", label: "知识条目", description: "结构化知识管理，编辑后实时同步检索", icon: Collection },
    { key: "library", label: "文档管理", description: "上传与管理 TXT/Markdown 原始文档", icon: Document },
    { key: "taxonomy", label: "分类标签", description: "管理知识分类与主题标签并快速筛选", icon: PriceTag },
    { key: "logs", label: "问答与检索", description: "查看个人问答历史与关键词/向量对比记录", icon: Clock },
  ];
  if (isAdmin.value) {
    items.push({ key: "users", label: "用户管理", description: "管理账号角色与启用状态", icon: User });
  }
  items.push({ key: "settings", label: "系统设置", description: "账号安全与运行配置概览", icon: Setting });
  return items;
});

const activeNav = computed(
  () => navItems.value.find((item) => item.key === activePage.value) ?? navItems.value[0],
);

const statusLabel = computed(() => {
  if (backendStatus.value === "online") return "后端在线";
  if (backendStatus.value === "offline") return "后端离线";
  return "检查中";
});

function saveSession(token, user) {
  authToken.value = token;
  currentUser.value = user;
  if (typeof window !== "undefined") {
    window.localStorage.setItem(TOKEN_STORAGE_KEY, token);
    window.localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(user));
  }
}

function clearSession(notice = "") {
  authToken.value = "";
  currentUser.value = null;
  documents.value = [];
  chatHistory.value = [];
  users.value = [];
  categories.value = [];
  tags.value = [];
  knowledgeEntries.value = [];
  retrievalRecords.value = [];
  chatCitations.value = [];
  selectedDocument.value = null;
  activePage.value = "home";
  authNotice.value = notice;
  if (typeof window !== "undefined") {
    window.localStorage.removeItem(TOKEN_STORAGE_KEY);
    window.localStorage.removeItem(USER_STORAGE_KEY);
  }
}

const apiFetch = createApiClient({
  getToken: () => authToken.value,
  onUnauthorized: (msg) => clearSession(msg),
});

function updateViewportState() {
  if (typeof window === "undefined") return;
  isMobile.value = window.innerWidth <= 900;
  if (!isMobile.value) {
    mobileDrawerOpen.value = false;
  }
}

function setActivePage(pageKey) {
  if (pageKey === "users" && !isAdmin.value) return;
  activePage.value = pageKey;
  mobileDrawerOpen.value = false;
  if (pageKey === "users" && isAdmin.value) loadUsers();
  if (pageKey === "entries") {
    loadTaxonomy();
    loadKnowledgeEntries();
  }
  if (pageKey === "taxonomy") loadTaxonomy();
  if (pageKey === "logs") loadChatHistory();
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
    if (backendStatus.value === "online" && !currentUser.value && authToken.value && !isCheckingAuth.value) {
      await restoreSession();
    }
  } catch (error) {
    backendStatus.value = "offline";
    backendMessage.value = error instanceof Error ? error.message : "连接失败";
  }
}

async function handleSubmitAuth({ mode, username, password, confirmPassword }) {
  authError.value = "";
  authNotice.value = "";

  if (!username || !password) {
    authError.value = "请输入用户名和密码。";
    return;
  }
  if (mode === "register") {
    if (password.length < 6) {
      authError.value = "密码长度至少需要 6 位。";
      return;
    }
    if (password !== confirmPassword) {
      authError.value = "两次输入的密码不一致。";
      return;
    }
  }

  isSubmittingAuth.value = true;
  try {
    const endpoint = mode === "register" ? "/api/auth/register" : "/api/auth/login";
    let response;
    try {
      response = await fetch(`${apiBaseUrl}${endpoint}`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ username, password }),
      });
    } catch {
      throw new Error("无法连接后端服务，请确认 8080 端口后端已启动。");
    }

    let result = null;
    try {
      result = await response.json();
    } catch {
      result = null;
    }

    if (!response.ok || result?.success === false) {
      if (!result && response.status >= 500) {
        throw new Error("后端服务未启动或暂时无法连接，请确认 8080 端口后端已启动。");
      }
      throw new Error(result?.message || `HTTP ${response.status}`);
    }

    saveSession(result.data.token, result.data.user);
    ElMessage.success(mode === "register" ? "注册成功，已自动登录" : `欢迎回来，${result.data.user.username}`);
    await initializeWorkspace();
  } catch (error) {
    authError.value = error instanceof Error ? error.message : "操作失败，请稍后重试。";
  } finally {
    isSubmittingAuth.value = false;
  }
}

async function handleLogout() {
  try {
    await ElMessageBox.confirm("确定退出当前登录账号吗？", "退出确认", {
      confirmButtonText: "退出登录",
      cancelButtonText: "取消",
      type: "warning",
    });
    clearSession("已安全退出登录。");
  } catch {
    // cancelled
  }
}

async function restoreSession() {
  isCheckingAuth.value = true;
  if (typeof window === "undefined") {
    isCheckingAuth.value = false;
    return;
  }

  const savedToken = window.localStorage.getItem(TOKEN_STORAGE_KEY);
  if (!savedToken) {
    isCheckingAuth.value = false;
    return;
  }

  authToken.value = savedToken;
  try {
    const result = await apiFetch("/api/auth/me");
    saveSession(savedToken, result.data);
    await initializeWorkspace();
  } catch {
    if (authToken.value) {
      authNotice.value = "后端暂时离线，待 8080 端口后端启动后点右上角「刷新」即可自动恢复登录状态。";
    }
  } finally {
    isCheckingAuth.value = false;
  }
}

async function initializeWorkspace() {
  uploadMessage.value = isAdmin.value
    ? "支持 TXT、MD、Markdown，单个文件不超过 5MB"
    : "当前为普通用户，可浏览知识库并提问；上传与删除文档需要管理员权限";
  await Promise.all([
    loadDocuments(),
    loadChatHistory(),
    loadTaxonomy(),
    loadKnowledgeEntries(),
  ]);
  if (isAdmin.value) {
    await loadUsers();
  }
}

function queryHeaderSearch(queryString, cb) {
  const kw = (queryString || "").trim().toLowerCase();
  const candidates = [
    ...navItems.value.map((item) => ({
      value: item.label,
      subtitle: item.description,
      tag: "页面",
      kind: "page",
      pageKey: item.key,
    })),
    ...knowledgeEntries.value.slice(0, 8).map((entry) => ({
      value: entry.title,
      subtitle: `${entry.categoryName || "未分类"} · ${entry.chunkCount} chunks`,
      tag: "知识条目",
      kind: "entry",
      entry,
    })),
    ...documents.value.slice(0, 8).map((doc) => ({
      value: doc.fileName,
      subtitle: `${doc.type} · ${doc.chunkCount} chunks`,
      tag: "文档",
      kind: "document",
      document: doc,
    })),
    ...chatHistory.value.slice(0, 6).map((item) => ({
      value: item.question,
      subtitle: `${item.model} · ${item.citationCount} 引用`,
      tag: "历史",
      kind: "history",
      history: item,
    })),
  ];

  const matched = kw
    ? candidates.filter(
        (c) =>
          c.value.toLowerCase().includes(kw) ||
          c.subtitle.toLowerCase().includes(kw) ||
          c.tag.toLowerCase().includes(kw),
      )
    : candidates.slice(0, 8);
  cb(matched.slice(0, 10));
}

function handleHeaderSearchSelect(item) {
  headerSearchQuery.value = "";
  if (item.kind === "page") setActivePage(item.pageKey);
  else if (item.kind === "document") openDocumentDetails(item.document);
  else if (item.kind === "history") openChatHistory(item.history);
  else if (item.kind === "entry") {
    activePage.value = "entries";
    setTimeout(() => knowledgeEntriesRef.value?.openDetail(item.entry), 0);
  }
}

/* ---------- Documents ---------- */
async function loadDocuments() {
  if (!authToken.value) return;
  isLoadingDocuments.value = true;
  try {
    const result = await apiFetch("/api/documents");
    documents.value = (result?.data || []).map(normalizeDocument);
  } catch (error) {
    uploadMessage.value = error instanceof Error ? `加载文档失败：${error.message}` : "加载文档失败";
  } finally {
    isLoadingDocuments.value = false;
  }
}

function openFilePicker() {
  if (!isAdmin.value) return;
  fileInputRef.value?.click();
}

async function uploadDocument(event) {
  const file = event.target.files?.[0];
  if (!file || isUploading.value) return;

  isUploading.value = true;
  uploadMessage.value = `正在上传 ${file.name}...`;
  try {
    const formData = new FormData();
    formData.append("file", file);
    const result = await apiFetch("/api/documents/upload", {
      method: "POST",
      body: formData,
    });
    const uploaded = result.data;
    uploadMessage.value = `${uploaded.fileName} 解析成功，${uploaded.charCount} 个字符，切分为 ${uploaded.chunkCount} 个 chunk。`;
    ElMessage.success(`《${uploaded.fileName}》上传并切分成功`);
    await loadDocuments();
  } catch (error) {
    const msg = error instanceof Error ? error.message : "上传失败";
    uploadMessage.value = `上传失败：${msg}`;
    ElMessage.error(msg);
  } finally {
    isUploading.value = false;
    event.target.value = "";
  }
}

async function deleteDocument(doc) {
  if (!isAdmin.value || deletingDocumentId.value) return;
  try {
    await ElMessageBox.confirm(`确定删除《${doc.fileName}》吗？对应 chunks 也会一并删除。`, "删除文档", {
      confirmButtonText: "确认删除",
      cancelButtonText: "取消",
      type: "warning",
    });
  } catch {
    return;
  }

  deletingDocumentId.value = doc.documentId;
  try {
    await apiFetch(`/api/documents/${doc.documentId}`, { method: "DELETE" });
    documents.value = documents.value.filter((item) => item.documentId !== doc.documentId);
    uploadMessage.value = `已删除 ${doc.fileName}`;
    ElMessage.success(`已删除《${doc.fileName}》`);
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : "删除文档失败");
  } finally {
    deletingDocumentId.value = "";
  }
}

async function openDocumentDetails(doc) {
  selectedDocument.value = doc;
  selectedDocumentChunks.value = [];
  documentDetailsError.value = "";
  isLoadingDocumentDetails.value = true;
  try {
    const result = await apiFetch(`/api/documents/${doc.documentId}/chunks`);
    selectedDocumentChunks.value = result?.data || [];
  } catch (error) {
    documentDetailsError.value = error instanceof Error ? `加载切分结果失败：${error.message}` : "加载切分结果失败";
  } finally {
    isLoadingDocumentDetails.value = false;
  }
}

function openEntryChunks(entry) {
  if (!entry?.documentId) return;
  openDocumentDetails({
    documentId: entry.documentId,
    fileName: `[知识条目] ${entry.title}`,
    charCount: (entry.title?.length || 0) + (entry.content?.length || 0),
    chunkCount: entry.chunkCount,
    updatedAt: entry.updatedAtLabel || formatTime(entry.updatedAt),
    preview: entry.preview,
  });
}

/* ---------- Chat & Retrieval ---------- */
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
  retrievalRecords.value = retrievalRecords.value.slice(0, 20);
}

async function sendQuestion() {
  const trimmedQuestion = question.value.trim();
  if (!trimmedQuestion || isSending.value) return;

  isSending.value = true;
  lastQuestion.value = trimmedQuestion;
  answerStatus.value = "正在生成回答";
  chatAnswer.value = "后端正在检索知识库并请求大模型，请稍等...";
  chatCitations.value = [];

  try {
    const result = await apiFetch("/api/chat", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        question: trimmedQuestion,
        model: chatModel.value,
        temperature: 0.3,
        maxTokens: 512,
      }),
    });
    chatAnswer.value = result?.data?.answer || "后端没有返回回答内容";
    chatCitations.value = result?.data?.citations || [];
    retrievalMode.value = "RAG 回答";
    answerStatus.value = `回答完成 · ${result?.data?.model ?? chatModel.value}`;
    await loadChatHistory();
  } catch (error) {
    const msg = error instanceof Error ? error.message : "请求失败";
    chatAnswer.value = `请求失败：${msg}`;
    answerStatus.value = "生成失败";
    ElMessage.error(msg);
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
  chatAnswer.value = "正在从文档与知识条目 chunks 中执行关键词匹配，不会消耗大模型额度。";
  chatCitations.value = [];

  try {
    const result = await apiFetch("/api/retrieval/debug", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ question: trimmedQuestion, topK: topK.value }),
    });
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
      ? "下面是本次关键词检索命中的知识片段。确认相关性后再点击「发送」生成回答会更可靠。"
      : "未命中相关片段，可以尝试换一种问法，或补充相关文档/知识条目。";
  } catch (error) {
    const msg = error instanceof Error ? error.message : "检索失败";
    chatAnswer.value = `检索失败：${msg}`;
    answerStatus.value = "检索失败";
    ElMessage.error(msg);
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
  answerStatus.value = "正在调用 Python Embedding 服务";
  chatAnswer.value = "正在计算问题与知识片段的余弦相似度，不会消耗大模型额度。";
  chatCitations.value = [];

  try {
    const result = await apiFetch("/api/retrieval/vector-debug", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ question: trimmedQuestion, topK: topK.value }),
    });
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
      ? "下面是向量检索命中的片段，score 表示余弦相似度（越接近 1 越相似）。"
      : "向量检索没有返回结果，请确认已有知识内容且 Python Embedding 服务（8001）已启动。";
  } catch (error) {
    const msg = error instanceof Error ? error.message : "向量检索失败";
    chatAnswer.value = `向量检索失败：${msg}`;
    answerStatus.value = "向量检索失败";
    ElMessage.error(msg);
  } finally {
    isVectorRetrieving.value = false;
  }
}

/* ---------- Chat History ---------- */
async function loadChatHistory() {
  if (!authToken.value) return;
  isLoadingHistory.value = true;
  historyError.value = "";
  try {
    const result = await apiFetch("/api/chat/history");
    chatHistory.value = (result.data || []).map((item) => ({
      ...item,
      createdAtLabel: formatTime(item.createdAt),
    }));
  } catch (error) {
    historyError.value = "加载问答历史失败：" + (error instanceof Error ? error.message : "未知错误");
  } finally {
    isLoadingHistory.value = false;
  }
}

function openChatHistory(item) {
  lastQuestion.value = item.question;
  chatAnswer.value = item.answer;
  chatCitations.value = item.citations || [];
  answerStatus.value = `历史回答 · ${item.model}`;
  retrievalMode.value = "问答历史";
  setActivePage("chat");
}

async function clearChatHistory() {
  try {
    await ElMessageBox.confirm("确定清空当前账号的所有问答历史和引用快照吗？", "清空问答历史", {
      confirmButtonText: "确认清空",
      cancelButtonText: "取消",
      type: "warning",
    });
  } catch {
    return;
  }

  isClearingHistory.value = true;
  try {
    await apiFetch("/api/chat/history", { method: "DELETE" });
    chatHistory.value = [];
    ElMessage.success("已清空当前账号的问答历史");
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : "清空问答历史失败");
  } finally {
    isClearingHistory.value = false;
  }
}

/* ---------- Taxonomy ---------- */
async function loadTaxonomy() {
  if (!authToken.value) return;
  isLoadingTaxonomy.value = true;
  taxonomyError.value = "";
  try {
    const [catRes, tagRes] = await Promise.all([
      apiFetch("/api/categories"),
      apiFetch("/api/tags"),
    ]);
    categories.value = catRes.data || [];
    tags.value = tagRes.data || [];
  } catch (error) {
    taxonomyError.value = error instanceof Error ? `加载分类和标签失败：${error.message}` : "加载分类和标签失败";
  } finally {
    isLoadingTaxonomy.value = false;
  }
}

async function createCategory({ name, onSuccess }) {
  isSubmittingTaxonomy.value = true;
  try {
    const result = await apiFetch("/api/categories", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ name }),
    });
    ElMessage.success(`已新增分类「${result.data.name}」`);
    onSuccess?.();
    await loadTaxonomy();
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : "新增分类失败");
  } finally {
    isSubmittingTaxonomy.value = false;
  }
}

async function renameCategory(category) {
  try {
    const { value } = await ElMessageBox.prompt("请输入新的分类名称", "重命名分类", {
      inputValue: category.name,
      confirmButtonText: "保存",
      cancelButtonText: "取消",
      inputValidator: (v) => (v && v.trim() ? true : "分类名称不能为空"),
    });
    if (value.trim() === category.name) return;
    const result = await apiFetch(`/api/categories/${category.id}`, {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ name: value.trim() }),
    });
    ElMessage.success(`分类已重命名为「${result.data.name}」`);
    await Promise.all([loadTaxonomy(), loadKnowledgeEntries()]);
  } catch (error) {
    if (error !== "cancel" && error !== "close") {
      ElMessage.error(error instanceof Error ? error.message : "修改分类失败");
    }
  }
}

async function deleteCategory(category) {
  try {
    await ElMessageBox.confirm(
      `确定删除分类「${category.name}」吗？关联的知识条目正文会被保留，分类将变为未分类。`,
      "删除分类",
      { confirmButtonText: "确认删除", cancelButtonText: "取消", type: "warning" },
    );
    await apiFetch(`/api/categories/${category.id}`, { method: "DELETE" });
    if (entryFilterCategoryId.value === category.id) entryFilterCategoryId.value = "";
    ElMessage.success(`已删除分类「${category.name}」`);
    await Promise.all([loadTaxonomy(), loadKnowledgeEntries()]);
  } catch (error) {
    if (error !== "cancel" && error !== "close") {
      ElMessage.error(error instanceof Error ? error.message : "删除分类失败");
    }
  }
}

async function createTag({ name, onSuccess }) {
  isSubmittingTaxonomy.value = true;
  try {
    const result = await apiFetch("/api/tags", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ name }),
    });
    ElMessage.success(`已新增标签「#${result.data.name}」`);
    onSuccess?.();
    await loadTaxonomy();
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : "新增标签失败");
  } finally {
    isSubmittingTaxonomy.value = false;
  }
}

async function renameTag(tag) {
  try {
    const { value } = await ElMessageBox.prompt("请输入新的标签名称", "重命名标签", {
      inputValue: tag.name,
      confirmButtonText: "保存",
      cancelButtonText: "取消",
      inputValidator: (v) => (v && v.trim() ? true : "标签名称不能为空"),
    });
    if (value.trim() === tag.name) return;
    const result = await apiFetch(`/api/tags/${tag.id}`, {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ name: value.trim() }),
    });
    ElMessage.success(`标签已重命名为「#${result.data.name}」`);
    await Promise.all([loadTaxonomy(), loadKnowledgeEntries()]);
  } catch (error) {
    if (error !== "cancel" && error !== "close") {
      ElMessage.error(error instanceof Error ? error.message : "修改标签失败");
    }
  }
}

async function deleteTag(tag) {
  try {
    await ElMessageBox.confirm(
      `确定删除标签「#${tag.name}」吗？关联的知识条目正文会被保留。`,
      "删除标签",
      { confirmButtonText: "确认删除", cancelButtonText: "取消", type: "warning" },
    );
    await apiFetch(`/api/tags/${tag.id}`, { method: "DELETE" });
    if (entryFilterTagId.value === tag.id) entryFilterTagId.value = "";
    ElMessage.success(`已删除标签「#${tag.name}」`);
    await Promise.all([loadTaxonomy(), loadKnowledgeEntries()]);
  } catch (error) {
    if (error !== "cancel" && error !== "close") {
      ElMessage.error(error instanceof Error ? error.message : "删除标签失败");
    }
  }
}

function jumpToEntriesWithFilter({ categoryId = "", tagId = "" }) {
  entryFilterKeyword.value = "";
  entryFilterCategoryId.value = categoryId;
  entryFilterTagId.value = tagId;
  activePage.value = "entries";
  loadKnowledgeEntries();
}

/* ---------- Knowledge Entries ---------- */
async function loadKnowledgeEntries() {
  if (!authToken.value) return;
  isLoadingEntries.value = true;
  entriesError.value = "";
  try {
    const params = new URLSearchParams();
    if (entryFilterKeyword.value.trim()) params.set("keyword", entryFilterKeyword.value.trim());
    if (entryFilterCategoryId.value) params.set("categoryId", entryFilterCategoryId.value);
    if (entryFilterTagId.value) params.set("tagId", entryFilterTagId.value);
    const query = params.toString();
    const result = await apiFetch(`/api/knowledge-entries${query ? `?${query}` : ""}`);
    knowledgeEntries.value = (result.data || []).map(normalizeEntry);
  } catch (error) {
    entriesError.value = error instanceof Error ? `加载知识条目失败：${error.message}` : "加载知识条目失败";
  } finally {
    isLoadingEntries.value = false;
  }
}

function resetEntryFilters() {
  entryFilterKeyword.value = "";
  entryFilterCategoryId.value = "";
  entryFilterTagId.value = "";
  loadKnowledgeEntries();
}

async function saveKnowledgeEntry({ id, payload, onSuccess, onError }) {
  isSavingEntry.value = true;
  try {
    const isEdit = Boolean(id);
    const path = isEdit ? `/api/knowledge-entries/${id}` : "/api/knowledge-entries";
    const result = await apiFetch(path, {
      method: isEdit ? "PUT" : "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    });
    const saved = result.data;
    ElMessage.success(
      isEdit
        ? `已更新《${saved.title}》，并同步刷新 ${saved.chunkCount} 个可检索 chunk`
        : `已新建《${saved.title}》，并生成 ${saved.chunkCount} 个可检索 chunk`,
    );
    onSuccess?.();
    await Promise.all([loadKnowledgeEntries(), loadTaxonomy()]);
  } catch (error) {
    onError?.(error instanceof Error ? error.message : "保存知识条目失败");
  } finally {
    isSavingEntry.value = false;
  }
}

async function deleteKnowledgeEntry(entry) {
  if (!isAdmin.value || deletingEntryId.value) return;
  try {
    await ElMessageBox.confirm(
      `确定删除知识条目《${entry.title}》吗？其同步生成的检索片段也会一并移除。`,
      "删除知识条目",
      { confirmButtonText: "确认删除", cancelButtonText: "取消", type: "warning" },
    );
  } catch {
    return;
  }

  deletingEntryId.value = entry.id;
  try {
    await apiFetch(`/api/knowledge-entries/${entry.id}`, { method: "DELETE" });
    ElMessage.success(`已删除知识条目《${entry.title}》`);
    await Promise.all([loadKnowledgeEntries(), loadTaxonomy()]);
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : "删除知识条目失败");
  } finally {
    deletingEntryId.value = "";
  }
}

function openEntryFromPortal(entry) {
  activePage.value = "entries";
  setTimeout(() => knowledgeEntriesRef.value?.openDetail(entry), 0);
}

/* ---------- Users ---------- */
async function loadUsers() {
  if (!isAdmin.value) return;
  isLoadingUsers.value = true;
  usersError.value = "";
  try {
    const result = await apiFetch("/api/users");
    users.value = (result.data || []).map((user) => ({
      ...user,
      createdAtLabel: formatTime(user.createdAt),
    }));
  } catch (error) {
    usersError.value = error instanceof Error ? `加载用户失败：${error.message}` : "加载用户失败";
  } finally {
    isLoadingUsers.value = false;
  }
}

async function toggleUserRole(user) {
  if (updatingUserId.value) return;
  const nextRole = user.role === "ADMIN" ? "USER" : "ADMIN";
  const nextLabel = nextRole === "ADMIN" ? "管理员" : "普通用户";
  try {
    await ElMessageBox.confirm(`确定将用户「${user.username}」的角色调整为「${nextLabel}」吗？`, "修改角色", {
      confirmButtonText: "确认修改",
      cancelButtonText: "取消",
      type: "warning",
    });
  } catch {
    return;
  }

  updatingUserId.value = user.id;
  try {
    const result = await apiFetch(`/api/users/${user.id}/role`, {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ role: nextRole }),
    });
    ElMessage.success(`已将 ${result.data.username} 的角色修改为 ${result.data.roleName}`);
    await loadUsers();
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : "修改角色失败");
  } finally {
    updatingUserId.value = "";
  }
}

async function toggleUserStatus(user) {
  if (updatingUserId.value) return;
  const nextEnabled = !user.enabled;
  const actionLabel = nextEnabled ? "启用" : "禁用";
  try {
    await ElMessageBox.confirm(`确定${actionLabel}用户「${user.username}」吗？`, `${actionLabel}账号`, {
      confirmButtonText: `确认${actionLabel}`,
      cancelButtonText: "取消",
      type: "warning",
    });
  } catch {
    return;
  }

  updatingUserId.value = user.id;
  try {
    const result = await apiFetch(`/api/users/${user.id}/status`, {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ enabled: nextEnabled }),
    });
    ElMessage.success(`已${actionLabel}账号 ${result.data.username}`);
    await loadUsers();
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : "更新账号状态失败");
  } finally {
    updatingUserId.value = "";
  }
}

/* ---------- Password ---------- */
async function handleChangePassword({ oldPassword, newPassword, onSuccess, onError }) {
  isChangingPassword.value = true;
  try {
    await apiFetch("/api/auth/password", {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ oldPassword, newPassword }),
    });
    ElMessage.success("密码已更新，下次登录请使用新密码");
    onSuccess?.();
  } catch (error) {
    onError?.(error instanceof Error ? error.message : "修改密码失败");
  } finally {
    isChangingPassword.value = false;
  }
}

onMounted(() => {
  updateViewportState();
  window.addEventListener("resize", updateViewportState);
  checkBackendHealth();
  restoreSession();
});

onBeforeUnmount(() => {
  window.removeEventListener("resize", updateViewportState);
});
</script>

<template>
  <AuthView
    v-if="!currentUser"
    :backend-status="backendStatus"
    :backend-message="backendMessage"
    :is-checking-auth="isCheckingAuth"
    :is-submitting="isSubmittingAuth"
    :auth-error="authError"
    :auth-notice="authNotice"
    @submit-auth="handleSubmitAuth"
    @check-health="checkBackendHealth"
    @clear-error="authError = ''"
  />

  <el-container v-else class="layout-shell">
    <input ref="fileInputRef" class="file-input-hidden" type="file" accept=".txt,.md,.markdown" @change="uploadDocument" />

    <el-aside v-if="!isMobile" class="app-aside" :width="sidebarCollapsed ? '68px' : '220px'">
      <div class="aside-header">
        <div class="brand-row">
          <span class="brand-mark">智</span>
          <div v-if="!sidebarCollapsed" class="brand-text">
            <strong>智库问答</strong>
            <small>RAG 知识库系统</small>
          </div>
        </div>
      </div>

      <el-menu
        class="aside-menu"
        :default-active="activePage"
        :collapse="sidebarCollapsed"
        :collapse-transition="false"
        @select="setActivePage"
      >
        <el-menu-item v-for="item in navItems" :key="item.key" :index="item.key">
          <el-icon><component :is="item.icon" /></el-icon>
          <template #title>{{ item.label }}</template>
        </el-menu-item>
      </el-menu>

      <div class="aside-footer">
        <el-button
          text
          :icon="sidebarCollapsed ? Expand : Fold"
          @click="sidebarCollapsed = !sidebarCollapsed"
        >
          <span v-if="!sidebarCollapsed">收起菜单</span>
        </el-button>
      </div>
    </el-aside>

    <el-drawer v-model="mobileDrawerOpen" direction="ltr" size="240px" :with-header="false">
      <div class="aside-header" style="padding: 0 4px 12px;">
        <div class="brand-row">
          <span class="brand-mark">智</span>
          <div class="brand-text">
            <strong>智库问答</strong>
            <small>RAG 知识库系统</small>
          </div>
        </div>
      </div>
      <el-menu class="aside-menu" :default-active="activePage" @select="setActivePage">
        <el-menu-item v-for="item in navItems" :key="item.key" :index="item.key">
          <el-icon><component :is="item.icon" /></el-icon>
          <template #title>{{ item.label }}</template>
        </el-menu-item>
      </el-menu>
    </el-drawer>

    <el-container direction="vertical">
      <el-header class="app-header">
        <div class="header-left">
          <el-button v-if="isMobile" :icon="Expand" circle @click="mobileDrawerOpen = true" />
          <div class="header-title">
            <strong>{{ activeNav.label }}</strong>
            <span>{{ activeNav.description }}</span>
          </div>
        </div>

        <div class="header-right">
          <el-autocomplete
            v-model="headerSearchQuery"
            class="header-search"
            :fetch-suggestions="queryHeaderSearch"
            placeholder="快捷搜索页面、条目、文档"
            :prefix-icon="Search"
            clearable
            @select="handleHeaderSearchSelect"
          >
            <template #default="{ item }">
              <div style="display: flex; justify-content: space-between; align-items: center; gap: 8px;">
                <span style="overflow: hidden; text-overflow: ellipsis;">{{ item.value }}</span>
                <el-tag size="small" effect="plain">{{ item.tag }}</el-tag>
              </div>
            </template>
          </el-autocomplete>

          <el-select v-model="chatModel" style="width: 165px;" aria-label="模型选择">
            <el-option label="DeepSeek V4 Flash" value="deepseek-v4-flash" />
            <el-option label="DeepSeek V4 Pro" value="deepseek-v4-pro" />
            <el-option label="DeepSeek Chat" value="deepseek-chat" />
          </el-select>

          <el-tooltip :content="backendMessage" placement="bottom">
            <el-tag
              :type="backendStatus === 'online' ? 'success' : backendStatus === 'offline' ? 'danger' : 'info'"
              effect="light"
            >
              {{ statusLabel }}
            </el-tag>
          </el-tooltip>
          <el-button :icon="Refresh" circle title="刷新后端状态" @click="checkBackendHealth" />

          <el-tag :type="isAdmin ? 'success' : 'primary'" effect="plain">
            {{ currentUser.username }} · {{ currentUser.roleName }}
          </el-tag>
          <el-button :icon="SwitchButton" plain @click="handleLogout">退出</el-button>
        </div>
      </el-header>

      <el-main class="app-main">
        <HomePortalView
          v-if="activePage === 'home'"
          :current-user="currentUser"
          :is-admin="isAdmin"
          :documents="documents"
          :knowledge-entries="knowledgeEntries"
          :categories="categories"
          :tags="tags"
          :chat-history="chatHistory"
          @navigate="setActivePage"
          @open-document="openDocumentDetails"
          @open-entry="openEntryFromPortal"
          @open-history="openChatHistory"
        />

        <ChatWorkspaceView
          v-else-if="activePage === 'chat'"
          v-model:question="question"
          v-model:top-k="topK"
          :is-admin="isAdmin"
          :documents="documents"
          :knowledge-entries-count="knowledgeEntries.length"
          :is-loading-documents="isLoadingDocuments"
          :is-uploading="isUploading"
          :deleting-document-id="deletingDocumentId"
          :upload-message="uploadMessage"
          :last-question="lastQuestion"
          :chat-answer="chatAnswer"
          :answer-status="answerStatus"
          :retrieval-mode="retrievalMode"
          :chat-citations="chatCitations"
          :is-sending="isSending"
          :is-retrieving="isRetrieving"
          :is-vector-retrieving="isVectorRetrieving"
          @upload-click="openFilePicker"
          @open-document="openDocumentDetails"
          @delete-document="deleteDocument"
          @debug-keyword="debugRetrieval"
          @debug-vector="debugVectorRetrieval"
          @send-question="sendQuestion"
        />

        <KnowledgeEntriesView
          v-else-if="activePage === 'entries'"
          ref="knowledgeEntriesRef"
          v-model:filter-keyword="entryFilterKeyword"
          v-model:filter-category-id="entryFilterCategoryId"
          v-model:filter-tag-id="entryFilterTagId"
          :is-admin="isAdmin"
          :entries="knowledgeEntries"
          :categories="categories"
          :tags="tags"
          :is-loading="isLoadingEntries"
          :is-saving="isSavingEntry"
          :deleting-entry-id="deletingEntryId"
          :error="entriesError"
          @search="loadKnowledgeEntries"
          @reset="resetEntryFilters"
          @save-entry="saveKnowledgeEntry"
          @delete-entry="deleteKnowledgeEntry"
          @open-chunks="openEntryChunks"
        />

        <DocumentsView
          v-else-if="activePage === 'library'"
          :is-admin="isAdmin"
          :documents="documents"
          :is-loading="isLoadingDocuments"
          :is-uploading="isUploading"
          :deleting-document-id="deletingDocumentId"
          :upload-message="uploadMessage"
          @upload-click="openFilePicker"
          @refresh="loadDocuments"
          @open-document="openDocumentDetails"
          @delete-document="deleteDocument"
        />

        <TaxonomyView
          v-else-if="activePage === 'taxonomy'"
          :is-admin="isAdmin"
          :categories="categories"
          :tags="tags"
          :is-loading="isLoadingTaxonomy"
          :is-submitting="isSubmittingTaxonomy"
          :error="taxonomyError"
          @refresh="loadTaxonomy"
          @create-category="createCategory"
          @rename-category="renameCategory"
          @delete-category="deleteCategory"
          @create-tag="createTag"
          @rename-tag="renameTag"
          @delete-tag="deleteTag"
          @filter-entries="jumpToEntriesWithFilter"
        />

        <HistoryLogsView
          v-else-if="activePage === 'logs'"
          :username="currentUser.username"
          :chat-history="chatHistory"
          :retrieval-records="retrievalRecords"
          :is-loading-history="isLoadingHistory"
          :is-clearing-history="isClearingHistory"
          :history-error="historyError"
          @refresh-history="loadChatHistory"
          @clear-history="clearChatHistory"
          @open-history="openChatHistory"
          @clear-records="retrievalRecords = []"
        />

        <UsersView
          v-else-if="activePage === 'users' && isAdmin"
          :current-user-id="currentUser.id"
          :users="users"
          :is-loading="isLoadingUsers"
          :updating-user-id="updatingUserId"
          :error="usersError"
          @refresh="loadUsers"
          @toggle-role="toggleUserRole"
          @toggle-status="toggleUserStatus"
        />

        <SettingsView
          v-else
          :current-user="currentUser"
          :is-admin="isAdmin"
          :api-base-url="apiBaseUrl"
          :status-label="statusLabel"
          :backend-message="backendMessage"
          :chat-model="chatModel"
          :is-changing-password="isChangingPassword"
          @change-password="handleChangePassword"
        />
      </el-main>
    </el-container>

    <el-dialog
      v-model="chunkDialogVisible"
      :title="selectedDocument ? `${selectedDocument.fileName} · 切分片段` : '切分片段'"
      width="min(780px, 92vw)"
      destroy-on-close
    >
      <template v-if="selectedDocument">
        <el-alert
          :title="`切分规则：每段最多 500 字符，相邻片段保留 80 字符重叠（共 ${selectedDocument.charCount} 字符 · ${selectedDocument.chunkCount} chunks）`"
          type="info"
          :closable="false"
          show-icon
          style="margin-bottom: 14px;"
        />

        <div v-loading="isLoadingDocumentDetails" class="chunk-card-list">
          <el-alert
            v-if="documentDetailsError"
            :title="documentDetailsError"
            type="error"
            :closable="false"
            show-icon
          />
          <el-empty
            v-else-if="!isLoadingDocumentDetails && !selectedDocumentChunks.length"
            description="该内容暂无切分片段"
            :image-size="60"
          />
          <article v-for="chunk in selectedDocumentChunks" :key="chunk.id" class="chunk-card-item">
            <div class="card-header-row">
              <el-tag size="small" type="primary" effect="light">Chunk {{ chunk.index }}</el-tag>
              <el-text type="info" size="small">
                {{ chunk.charCount }} 字符 · 位置 {{ chunk.startOffset }} - {{ chunk.endOffset }}
              </el-text>
            </div>
            <p>{{ chunk.content }}</p>
          </article>
        </div>
      </template>
      <template #footer>
        <el-button @click="selectedDocument = null">关闭</el-button>
      </template>
    </el-dialog>
  </el-container>
</template>
