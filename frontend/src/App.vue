<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from "vue";

const apiBaseUrl = import.meta.env.DEV ? "" : "http://127.0.0.1:8080";
const TOKEN_STORAGE_KEY = "rag_auth_token";
const USER_STORAGE_KEY = "rag_auth_user";

const backendStatus = ref("checking");
const backendMessage = ref("正在连接后端服务");

const authToken = ref("");
const currentUser = ref(null);
const isCheckingAuth = ref(true);
const authMode = ref("login");
const authUsername = ref("");
const authPassword = ref("");
const authConfirmPassword = ref("");
const authError = ref("");
const authNotice = ref("");
const isSubmittingAuth = ref(false);

const chatModel = ref("deepseek-v4-flash");
const question = ref("");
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
const activePage = ref("chat");
const retrievalRecords = ref([]);
const chatHistory = ref([]);
const isLoadingHistory = ref(false);
const isClearingHistory = ref(false);
const historyError = ref("");
const selectedDocument = ref(null);
const selectedDocumentChunks = ref([]);
const isLoadingDocumentDetails = ref(false);
const documentDetailsError = ref("");
const sidebarExpanded = ref(false);
const sidebarMobileOpen = ref(false);
const isMobile = ref(false);
const topK = ref(5);
const headerSearchQuery = ref("");
const headerSearchFocused = ref(false);

const users = ref([]);
const isLoadingUsers = ref(false);
const updatingUserId = ref("");
const usersMessage = ref("");
const usersError = ref("");

const oldPassword = ref("");
const newPassword = ref("");
const confirmNewPassword = ref("");
const isChangingPassword = ref(false);
const passwordMessage = ref("");
const passwordError = ref("");

const isAdmin = computed(() => currentUser.value?.role === "ADMIN");

const navItems = computed(() => {
  const baseItems = [
    {
      key: "library",
      icon: "DB",
      label: "知识库",
      eyebrow: "Knowledge Base",
      title: "知识库",
      description: "管理文档、查看 chunk 规模，并核对数据库里的持久化结果。",
    },
    {
      key: "chat",
      icon: "AI",
      label: "智能问答",
      eyebrow: "RAG Chat",
      title: "智能问答",
      description: "围绕上传文档进行检索、问答和引用来源展示。",
    },
    {
      key: "logs",
      icon: "LG",
      label: "检索记录",
      eyebrow: "Retrieval Logs",
      title: "检索记录",
      description: "对比关键词检索与向量检索结果，查看个人问答历史。",
    },
  ];

  if (isAdmin.value) {
    baseItems.push({
      key: "users",
      icon: "US",
      label: "用户管理",
      eyebrow: "User Management",
      title: "用户管理",
      description: "管理系统账号、分配管理员与普通用户角色，并控制账号启用状态。",
    });
  }

  baseItems.push({
    key: "settings",
    icon: "ST",
    label: "系统设置",
    eyebrow: "Settings",
    title: "系统设置",
    description: "查看后端、模型、数据库配置，并修改当前账号密码。",
  });

  return baseItems;
});

const activeNav = computed(
  () => navItems.value.find((item) => item.key === activePage.value) ?? navItems.value[1],
);

const headerSearchActions = computed(() => {
  const pageActions = navItems.value.map((item) => ({
    id: `page-${item.key}`,
    kind: "page",
    label: item.title,
    description: item.eyebrow,
    meta: "Page",
    pageKey: item.key,
  }));

  const documentActions = documents.value.slice(0, 5).map((document) => ({
    id: `doc-${document.documentId}`,
    kind: "document",
    label: document.fileName,
    description: `${document.chunkCount} chunks`,
    meta: document.type,
    pageKey: "library",
    document,
  }));

  const recordActions = retrievalRecords.value.slice(0, 4).map((record) => ({
    id: `record-${record.id}`,
    kind: "record",
    label: record.query,
    description: `${record.type}检索 · ${record.matchedCount} 命中`,
    meta: "Log",
    pageKey: "logs",
  }));

  const historyActions = chatHistory.value.slice(0, 4).map((history) => ({
    id: `history-${history.id}`,
    kind: "history",
    label: history.question,
    description: `${history.model} · ${history.citationCount} 个引用`,
    meta: "History",
    pageKey: "chat",
    history,
  }));

  const citationActions = chatCitations.value.slice(0, 3).map((citation, index) => ({
    id: `citation-${citation.chunkId ?? index}`,
    kind: "citation",
    label: citation.fileName,
    description: `chunk-${citation.chunkIndex} · score ${citation.score ?? "-"}`,
    meta: citation.mode === "vector" ? "Vector" : "Source",
    pageKey: "chat",
  }));

  return [...pageActions, ...documentActions, ...recordActions, ...historyActions, ...citationActions];
});

const filteredHeaderSearchActions = computed(() => {
  const keyword = headerSearchQuery.value.trim().toLowerCase();
  if (!keyword) {
    return headerSearchActions.value.slice(0, 7);
  }

  return headerSearchActions.value
    .filter((action) =>
      [action.label, action.description, action.meta]
        .filter(Boolean)
        .some((value) => value.toLowerCase().includes(keyword)),
    )
    .slice(0, 7);
});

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
  retrievalRecords.value = [];
  chatCitations.value = [];
  selectedDocument.value = null;
  activePage.value = "chat";
  authNotice.value = notice;
  if (typeof window !== "undefined") {
    window.localStorage.removeItem(TOKEN_STORAGE_KEY);
    window.localStorage.removeItem(USER_STORAGE_KEY);
  }
}

async function apiFetch(path, options = {}) {
  const headers = new Headers(options.headers || {});
  if (authToken.value) {
    headers.set("Authorization", `Bearer ${authToken.value}`);
  }

  const response = await fetch(`${apiBaseUrl}${path}`, {
    ...options,
    headers,
  });

  let result = null;
  try {
    result = await response.json();
  } catch {
    result = null;
  }

  if (response.status === 401 && authToken.value) {
    clearSession(result?.message || "登录状态已失效，请重新登录。");
    throw new Error(result?.message || "登录状态已失效，请重新登录。");
  }

  if (!response.ok || result?.success === false) {
    if (!result && response.status >= 500) {
      throw new Error("后端服务未启动或暂时无法连接，请确认 8080 端口后端已启动。");
    }
    throw new Error(result?.message || `HTTP ${response.status}`);
  }

  return result;
}

function fillDemoAccount(username, password) {
  authMode.value = "login";
  authUsername.value = username;
  authPassword.value = password;
  authError.value = "";
}

async function submitAuth() {
  const username = authUsername.value.trim();
  const password = authPassword.value;
  authError.value = "";
  authNotice.value = "";

  if (!username || !password) {
    authError.value = "请输入用户名和密码。";
    return;
  }

  if (authMode.value === "register") {
    if (password.length < 6) {
      authError.value = "密码长度至少需要 6 位。";
      return;
    }
    if (password !== authConfirmPassword.value) {
      authError.value = "两次输入的密码不一致。";
      return;
    }
  }

  isSubmittingAuth.value = true;
  try {
    const endpoint = authMode.value === "register" ? "/api/auth/register" : "/api/auth/login";
    const response = await fetch(`${apiBaseUrl}${endpoint}`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ username, password }),
    });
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
    authPassword.value = "";
    authConfirmPassword.value = "";
    await initializeWorkspace();
  } catch (error) {
    authError.value = error instanceof Error ? error.message : "操作失败，请稍后重试。";
  } finally {
    isSubmittingAuth.value = false;
  }
}

function logout() {
  clearSession("已退出登录。");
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
  } catch (error) {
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
  await Promise.all([loadDocuments(), loadChatHistory()]);
  if (isAdmin.value) {
    await loadUsers();
  }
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

function updateViewportState() {
  if (typeof window === "undefined") return;
  isMobile.value = window.innerWidth <= 980;
  if (isMobile.value) {
    sidebarExpanded.value = false;
  } else {
    sidebarMobileOpen.value = false;
  }
}

function setActivePage(pageKey) {
  if (pageKey === "users" && !isAdmin.value) return;
  activePage.value = pageKey;
  if (pageKey === "users" && isAdmin.value) {
    loadUsers();
  }
  if (isMobile.value) {
    sidebarMobileOpen.value = false;
  }
}

function handleHeaderSearchFocus() {
  headerSearchFocused.value = true;
}

function handleHeaderSearchBlur() {
  window.setTimeout(() => {
    headerSearchFocused.value = false;
  }, 180);
}

function applyHeaderSearchAction(action) {
  if (action.pageKey) {
    setActivePage(action.pageKey);
  }

  if (action.kind === "record") {
    question.value = action.label;
  }

  if (action.kind === "citation") {
    question.value = `根据 ${action.label} 的相关片段回答问题`;
  }

  if (action.kind === "history" && action.history) {
    openChatHistory(action.history);
  }

  if (action.kind === "document" && action.document) {
    openDocumentDetails(action.document);
  }

  headerSearchQuery.value = action.label;
  headerSearchFocused.value = false;
}

function openSidebar() {
  if (isMobile.value) {
    sidebarMobileOpen.value = true;
  } else {
    sidebarExpanded.value = true;
  }
}

function closeSidebar() {
  if (isMobile.value) {
    sidebarMobileOpen.value = false;
  } else {
    sidebarExpanded.value = false;
  }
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

async function loadDocuments() {
  if (!authToken.value) return;
  isLoadingDocuments.value = true;

  try {
    const result = await apiFetch("/api/documents");
    documents.value = (result?.data || []).map(normalizeDocument);
  } catch (error) {
    uploadMessage.value = error instanceof Error
      ? `加载文档失败：${error.message}`
      : "加载文档失败";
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
      ? "下面是本次关键词检索命中的知识库片段。如果这些片段和问题相关，再调用大模型回答会更可靠。"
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
  chatAnswer.value = "正在把问题和 chunks 转成向量，并用余弦相似度计算 Top-K，不会调用 DeepSeek。";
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
      ? "下面是向量检索命中的片段。score 表示问题向量和 chunk 向量的余弦相似度，越接近 1 表示越相似。"
      : "向量检索没有返回结果。请确认已上传文档，并且 Python embedding 服务正在运行。";
  } catch (error) {
    chatAnswer.value = error instanceof Error
      ? `向量检索失败：${error.message}`
      : "向量检索失败";
    chatCitations.value = [];
    answerStatus.value = "向量检索失败";
  } finally {
    isVectorRetrieving.value = false;
  }
}

function openFilePicker() {
  if (!isAdmin.value) return;
  fileInputRef.value?.click();
}

async function openDocumentDetails(document) {
  selectedDocument.value = document;
  selectedDocumentChunks.value = [];
  documentDetailsError.value = "";
  isLoadingDocumentDetails.value = true;

  try {
    const result = await apiFetch(`/api/documents/${document.documentId}/chunks`);
    selectedDocumentChunks.value = result?.data || [];
  } catch (error) {
    documentDetailsError.value = error instanceof Error
      ? `加载切分结果失败：${error.message}`
      : "加载切分结果失败";
  } finally {
    isLoadingDocumentDetails.value = false;
  }
}

function closeDocumentDetails() {
  selectedDocument.value = null;
  selectedDocumentChunks.value = [];
  documentDetailsError.value = "";
}

function handleEscape(event) {
  if (event.key === "Escape" && selectedDocument.value) {
    closeDocumentDetails();
  }
}

async function uploadDocument(event) {
  const file = event.target.files?.[0];
  if (!file || isUploading.value) return;

  isUploading.value = true;
  uploadMessage.value = `正在上传 ${file.name}`;

  try {
    const formData = new FormData();
    formData.append("file", file);

    const result = await apiFetch("/api/documents/upload", {
      method: "POST",
      body: formData,
    });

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
  if (deletingDocumentId.value || !isAdmin.value) return;

  const confirmed = window.confirm(`确定删除《${document.fileName}》吗？对应 chunks 也会一起删除。`);
  if (!confirmed) return;

  deletingDocumentId.value = document.documentId;

  try {
    await apiFetch(`/api/documents/${document.documentId}`, {
      method: "DELETE",
    });

    documents.value = documents.value.filter((item) => item.documentId !== document.documentId);
    uploadMessage.value = `已删除 ${document.fileName}`;
  } catch (error) {
    uploadMessage.value = error instanceof Error ? `删除失败：${error.message}` : "删除失败";
  } finally {
    deletingDocumentId.value = "";
  }
}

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
  answerStatus.value = "历史回答 · " + item.model;
  retrievalMode.value = "问答历史";
  setActivePage("chat");
}

async function clearChatHistory() {
  if (!window.confirm("确定清空当前账号的所有问答历史和引用记录吗？")) return;
  isClearingHistory.value = true;
  historyError.value = "";
  try {
    await apiFetch("/api/chat/history", { method: "DELETE" });
    chatHistory.value = [];
  } catch (error) {
    historyError.value = "清空问答历史失败：" + (error instanceof Error ? error.message : "未知错误");
  } finally {
    isClearingHistory.value = false;
  }
}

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
  if (!window.confirm(`确定将用户「${user.username}」的角色调整为「${nextLabel}」吗？`)) return;

  updatingUserId.value = user.id;
  usersError.value = "";
  usersMessage.value = "";
  try {
    const result = await apiFetch(`/api/users/${user.id}/role`, {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ role: nextRole }),
    });
    usersMessage.value = `已将 ${result.data.username} 的角色修改为 ${result.data.roleName}`;
    await loadUsers();
  } catch (error) {
    usersError.value = error instanceof Error ? error.message : "修改角色失败";
  } finally {
    updatingUserId.value = "";
  }
}

async function toggleUserStatus(user) {
  if (updatingUserId.value) return;
  const nextEnabled = !user.enabled;
  const actionLabel = nextEnabled ? "启用" : "禁用";
  if (!window.confirm(`确定${actionLabel}用户「${user.username}」吗？`)) return;

  updatingUserId.value = user.id;
  usersError.value = "";
  usersMessage.value = "";
  try {
    const result = await apiFetch(`/api/users/${user.id}/status`, {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ enabled: nextEnabled }),
    });
    usersMessage.value = `已${actionLabel}账号 ${result.data.username}`;
    await loadUsers();
  } catch (error) {
    usersError.value = error instanceof Error ? error.message : "更新账号状态失败";
  } finally {
    updatingUserId.value = "";
  }
}

async function submitChangePassword() {
  passwordMessage.value = "";
  passwordError.value = "";

  if (!oldPassword.value || !newPassword.value) {
    passwordError.value = "请填写原密码和新密码。";
    return;
  }
  if (newPassword.value.length < 6) {
    passwordError.value = "新密码长度至少 6 位。";
    return;
  }
  if (newPassword.value !== confirmNewPassword.value) {
    passwordError.value = "两次输入的新密码不一致。";
    return;
  }

  isChangingPassword.value = true;
  try {
    await apiFetch("/api/auth/password", {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        oldPassword: oldPassword.value,
        newPassword: newPassword.value,
      }),
    });
    oldPassword.value = "";
    newPassword.value = "";
    confirmNewPassword.value = "";
    passwordMessage.value = "密码已更新，下次登录请使用新密码。";
  } catch (error) {
    passwordError.value = error instanceof Error ? error.message : "修改密码失败";
  } finally {
    isChangingPassword.value = false;
  }
}

onMounted(() => {
  updateViewportState();
  window.addEventListener("resize", updateViewportState);
  window.addEventListener("keydown", handleEscape);
  checkBackendHealth();
  restoreSession();
});

onBeforeUnmount(() => {
  window.removeEventListener("resize", updateViewportState);
  window.removeEventListener("keydown", handleEscape);
});
</script>

<template>
  <div v-if="!currentUser" class="auth-shell">
    <section class="auth-card">
      <div class="auth-card-top">
        <div class="brand">
          <span class="brand-mark">智</span>
          <div>
            <strong>智库问答</strong>
            <p class="auth-subtitle">基于 Spring Boot 的知识库问答系统</p>
          </div>
        </div>
        <div class="backend-health compact-health" :class="backendStatus">
          <span class="health-dot"></span>
          <strong>{{ statusLabel }}</strong>
          <button type="button" @click="checkBackendHealth">刷新</button>
        </div>
      </div>

      <div class="auth-tabs" role="tablist">
        <button
          type="button"
          class="auth-tab"
          :class="{ active: authMode === 'login' }"
          @click="authMode = 'login'; authError = ''"
        >
          账号登录
        </button>
        <button
          type="button"
          class="auth-tab"
          :class="{ active: authMode === 'register' }"
          @click="authMode = 'register'; authError = ''"
        >
          用户注册
        </button>
      </div>

      <div v-if="isCheckingAuth" class="document-empty">正在检查登录状态...</div>

      <form v-else class="auth-form" @submit.prevent="submitAuth">
        <label class="auth-field">
          <span>用户名</span>
          <input
            v-model="authUsername"
            type="text"
            autocomplete="username"
            placeholder="请输入用户名（3-32位字母/数字/下划线）"
          />
        </label>

        <label class="auth-field">
          <span>密码</span>
          <input
            v-model="authPassword"
            type="password"
            :autocomplete="authMode === 'login' ? 'current-password' : 'new-password'"
            placeholder="请输入密码（至少 6 位）"
          />
        </label>

        <label v-if="authMode === 'register'" class="auth-field">
          <span>确认密码</span>
          <input
            v-model="authConfirmPassword"
            type="password"
            autocomplete="new-password"
            placeholder="请再次输入密码"
          />
        </label>

        <div v-if="authNotice" class="auth-notice">{{ authNotice }}</div>
        <div v-if="authError" class="document-error">{{ authError }}</div>

        <button type="submit" class="primary-button auth-submit" :disabled="isSubmittingAuth">
          {{ isSubmittingAuth ? "提交中..." : authMode === "login" ? "登录进入系统" : "注册并登录" }}
        </button>
      </form>

      <div class="auth-demo-box">
        <div class="auth-demo-header">
          <strong>本地默认演示账号</strong>
          <span>支持不同角色权限对比演示</span>
        </div>
        <div class="auth-demo-actions">
          <button type="button" class="secondary-button compact-button" @click="fillDemoAccount('admin', 'admin123')">
            填入管理员（admin / admin123）
          </button>
          <button type="button" class="secondary-button compact-button" @click="fillDemoAccount('user', 'user123')">
            填入普通用户（user / user123）
          </button>
        </div>
      </div>
    </section>
  </div>

  <div v-else class="app-shell">
    <input ref="fileInputRef" class="file-input" type="file" accept=".txt,.md,.markdown" @change="uploadDocument" />
    <div v-if="sidebarMobileOpen" class="sidebar-backdrop" @click="closeSidebar"></div>
    <aside class="sidebar"
      :class="{ expanded: sidebarExpanded || isMobile, collapsed: !sidebarExpanded && !isMobile, mobile: isMobile, 'mobile-open': sidebarMobileOpen }"
      @mouseenter="!isMobile && openSidebar()" @mouseleave="!isMobile && closeSidebar()">
      <div class="sidebar-top">
        <div class="brand">
          <span class="brand-mark">智</span>
          <strong v-if="sidebarExpanded || isMobile">智库问答</strong>
        </div>
        <button v-if="isMobile" class="sidebar-close" aria-label="关闭菜单" @click="closeSidebar">×</button>
      </div>
      <nav class="nav-list" aria-label="主导航">
        <button v-for="item in navItems" :key="item.key" class="nav-item" :aria-label="item.label"
          :class="{ active: activePage === item.key }" @click="setActivePage(item.key)">
          <span class="nav-icon">{{ item.icon }}</span>
          <span v-if="sidebarExpanded || isMobile" class="nav-label">{{ item.label }}</span>
        </button>
      </nav>
    </aside>
    <main class="workspace">
      <header class="topbar">
        <div class="topbar-left">
          <button v-if="isMobile" class="menu-button" aria-label="打开菜单" @click="openSidebar">☰</button>
          <strong>{{ activeNav.title }}</strong>
        </div>
        <div class="search-shell">
          <div class="search-box" :class="{ active: headerSearchFocused }">
            <input v-model="headerSearchQuery" placeholder="搜索页面、文档和问答" aria-label="搜索"
              @focus="handleHeaderSearchFocus" @blur="handleHeaderSearchBlur"
              @keydown.enter="filteredHeaderSearchActions.length && applyHeaderSearchAction(filteredHeaderSearchActions[0])" />
          </div>
          <div v-if="headerSearchFocused" class="search-panel">
            <button v-for="action in filteredHeaderSearchActions" :key="action.id" class="search-item"
              @mousedown.prevent @click="applyHeaderSearchAction(action)">
              <span class="search-item-main"><strong>{{ action.label }}</strong><span>{{ action.description }}</span></span>
              <em>{{ action.meta }}</em>
            </button>
            <div v-if="!filteredHeaderSearchActions.length" class="search-empty">未找到匹配内容</div>
          </div>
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
        <div class="user-chip">
          <div class="user-chip-meta">
            <strong>{{ currentUser.username }}</strong>
            <span class="role-badge" :class="{ admin: isAdmin }">{{ currentUser.roleName }}</span>
          </div>
          <button type="button" class="secondary-button compact-button" @click="logout">退出</button>
        </div>
      </header>

      <section v-if="activePage === 'chat'" class="content-grid">
        <section class="panel knowledge-panel">
          <div class="panel-heading">
            <h1>文档管理</h1>
            <div class="upload-actions">
              <button
                v-if="isAdmin"
                class="primary-button"
                type="button"
                :disabled="isUploading"
                @click="openFilePicker"
              >
                {{ isUploading ? "上传中" : "上传文档" }}
              </button>
              <span v-else class="role-hint">只读浏览</span>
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
              {{ isAdmin ? "还没有文档。先上传一个 Markdown 或 TXT 文件。" : "知识库暂无文档，请等待管理员上传。" }}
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
                  class="secondary-button compact-button"
                  @click="openDocumentDetails(doc)"
                >
                  查看 chunks
                </button>
                <button
                  v-if="isAdmin"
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
                调试 Top-K
                <input v-model="topK" type="range" min="1" max="10" />
                <strong>{{ topK }}</strong>
              </label>
              <span class="retrieval-badge">问答主链路：关键词检索</span>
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
            <input
              v-model="question"
              aria-label="输入问题"
              placeholder="用三句话解释 RAG 的核心流程。"
            />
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

      <section v-else-if="activePage === 'library'" class="page-content">
        <div class="page-hero">
          <p class="eyebrow">{{ activeNav.eyebrow }}</p>
          <h1>{{ activeNav.title }}</h1>
          <span>{{ activeNav.description }}</span>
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
            <button
              v-if="isAdmin"
              class="primary-button"
              type="button"
              :disabled="isUploading"
              @click="openFilePicker"
            >
              {{ isUploading ? "上传中" : "上传文档" }}
            </button>
            <span v-else class="role-hint">普通用户仅支持浏览与检索</span>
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
              <div class="document-actions library-actions">
                <div class="document-meta">
                  <span>{{ doc.updatedAt }}</span>
                  <strong>{{ doc.chunkCount }} chunks</strong>
                </div>
                <button
                  class="secondary-button compact-button"
                  type="button"
                  @click="openDocumentDetails(doc)"
                >
                  查看详情
                </button>
                <button
                  v-if="isAdmin"
                  class="danger-button"
                  type="button"
                  :disabled="deletingDocumentId === doc.documentId"
                  @click="deleteDocument(doc)"
                >
                  {{ deletingDocumentId === doc.documentId ? "删除中" : "删除" }}
                </button>
              </div>
            </article>
          </div>
        </section>
      </section>

      <section v-else-if="activePage === 'logs'" class="page-content">
        <div class="page-hero">
          <p class="eyebrow">{{ activeNav.eyebrow }}</p>
          <h1>{{ activeNav.title }}</h1>
          <span>{{ activeNav.description }}</span>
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

        <section class="panel page-panel">
          <div class="panel-heading">
            <div>
              <p class="eyebrow">Chat History</p>
              <h2>我的问答历史（{{ currentUser.username }}）</h2>
            </div>
            <div class="history-actions">
              <button class="secondary-button" type="button" @click="loadChatHistory">刷新</button>
              <button class="danger-button" type="button" :disabled="isClearingHistory" @click="clearChatHistory">
                {{ isClearingHistory ? "清空中" : "清空历史" }}
              </button>
            </div>
          </div>
          <div class="record-list">
            <div v-if="historyError" class="document-error">{{ historyError }}</div>
            <div v-if="isLoadingHistory" class="document-empty">正在加载问答历史...</div>
            <div v-else-if="!chatHistory.length" class="document-empty">暂无问答历史。完成一次发送后，这里会自动记录你的问题和回答（各账号独立隔离）。</div>
            <button
              v-for="item in chatHistory"
              v-else
              :key="item.id"
              class="history-row"
              type="button"
              @click="openChatHistory(item)"
            >
              <div>
                <strong>{{ item.question }}</strong>
                <span>{{ item.createdAtLabel }}</span>
              </div>
              <p>{{ item.answer }}</p>
              <div class="record-stats">
                <span>{{ item.model }}</span>
                <span>{{ item.citationCount }} 个引用</span>
              </div>
            </button>
          </div>
        </section>
      </section>

      <section v-else-if="activePage === 'users' && isAdmin" class="page-content">
        <div class="page-hero">
          <p class="eyebrow">{{ activeNav.eyebrow }}</p>
          <h1>{{ activeNav.title }}</h1>
          <span>{{ activeNav.description }}</span>
        </div>

        <section class="panel page-panel">
          <div class="panel-heading">
            <div>
              <p class="eyebrow">Accounts</p>
              <h2>系统账号列表（共 {{ users.length }} 人）</h2>
            </div>
            <button class="secondary-button" type="button" :disabled="isLoadingUsers" @click="loadUsers">
              {{ isLoadingUsers ? "刷新中" : "刷新列表" }}
            </button>
          </div>

          <div v-if="usersMessage" class="auth-notice">{{ usersMessage }}</div>
          <div v-if="usersError" class="document-error">{{ usersError }}</div>

          <div class="user-list">
            <div v-if="isLoadingUsers" class="document-empty">正在加载用户列表...</div>
            <div v-else-if="!users.length" class="document-empty">暂无用户记录。</div>
            <article v-for="user in users" v-else :key="user.id" class="user-row">
              <div class="user-row-main">
                <div class="user-row-title">
                  <strong>{{ user.username }}</strong>
                  <span class="role-badge" :class="{ admin: user.role === 'ADMIN' }">{{ user.roleName }}</span>
                  <span class="status-pill" :class="{ disabled: !user.enabled }">
                    {{ user.enabled ? "已启用" : "已禁用" }}
                  </span>
                  <span v-if="user.id === currentUser.id" class="self-tag">当前登录</span>
                </div>
                <small>ID {{ user.id }} · 创建于 {{ user.createdAtLabel }}</small>
              </div>
              <div class="user-row-actions">
                <button
                  type="button"
                  class="secondary-button compact-button"
                  :disabled="updatingUserId === user.id || user.id === currentUser.id"
                  @click="toggleUserRole(user)"
                >
                  {{ user.role === "ADMIN" ? "设为普通用户" : "设为管理员" }}
                </button>
                <button
                  type="button"
                  :class="user.enabled ? 'danger-button' : 'primary-button compact-button'"
                  :disabled="updatingUserId === user.id || user.id === currentUser.id"
                  @click="toggleUserStatus(user)"
                >
                  {{ user.enabled ? "禁用账号" : "启用账号" }}
                </button>
              </div>
            </article>
          </div>
        </section>
      </section>

      <section v-else class="page-content">
        <div class="page-hero">
          <p class="eyebrow">{{ activeNav.eyebrow }}</p>
          <h1>{{ activeNav.title }}</h1>
          <span>{{ activeNav.description }}</span>
        </div>

        <div class="settings-grid">
          <section class="panel settings-panel">
            <p class="eyebrow">Account Security</p>
            <h2>账号与密码</h2>
            <dl>
              <dt>当前账号</dt>
              <dd>{{ currentUser.username }}（{{ currentUser.roleName }}）</dd>
              <dt>权限范围</dt>
              <dd>{{ isAdmin ? "文档上传/删除、用户管理、检索与问答" : "知识浏览、检索调试、智能问答与个人历史" }}</dd>
            </dl>
            <form class="password-form" @submit.prevent="submitChangePassword">
              <input v-model="oldPassword" type="password" placeholder="输入原密码" autocomplete="current-password" />
              <input v-model="newPassword" type="password" placeholder="输入新密码（至少 6 位）" autocomplete="new-password" />
              <input v-model="confirmNewPassword" type="password" placeholder="再次确认新密码" autocomplete="new-password" />
              <div v-if="passwordMessage" class="auth-notice">{{ passwordMessage }}</div>
              <div v-if="passwordError" class="document-error">{{ passwordError }}</div>
              <button type="submit" class="primary-button" :disabled="isChangingPassword">
                {{ isChangingPassword ? "修改中..." : "修改密码" }}
              </button>
            </form>
          </section>

          <section class="panel settings-panel">
            <p class="eyebrow">Backend</p>
            <h2>后端服务</h2>
            <dl>
              <dt>Base URL</dt>
              <dd>{{ apiBaseUrl || "Vite 代理 → http://127.0.0.1:8080" }}</dd>
              <dt>状态</dt>
              <dd>{{ statusLabel }} · {{ backendMessage }}</dd>
              <dt>认证方式</dt>
              <dd>Bearer Token（HMAC-SHA256 签名）+ 后端拦截器角色校验</dd>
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
            <h2>数据库（11 张表）</h2>
            <dl>
              <dt>本地开发</dt>
              <dd>H2 file database（默认）</dd>
              <dt>正式数据库</dt>
              <dd>MySQL 8.1 · rag_knowledge（Profile 切换）</dd>
              <dt>数据表</dt>
              <dd>documents、document_chunks、chat_history、chat_history_citations、users、roles、user_roles、categories、tags、knowledge_entries、knowledge_entry_tags</dd>
            </dl>
          </section>
        </div>
      </section>
    </main>

    <div
      v-if="selectedDocument"
      class="document-dialog-backdrop"
      role="presentation"
      @click.self="closeDocumentDetails"
    >
      <section
        class="document-dialog"
        role="dialog"
        aria-modal="true"
        :aria-label="`${selectedDocument.fileName} 文档详情`"
      >
        <header class="document-dialog-header">
          <div>
            <p class="eyebrow">Chunk Details</p>
            <h2>{{ selectedDocument.fileName }}</h2>
            <span>
              {{ selectedDocument.charCount }} 字符 · {{ selectedDocument.chunkCount }} chunks · {{ selectedDocument.updatedAt }}
            </span>
          </div>
          <button type="button" aria-label="关闭文档详情" @click="closeDocumentDetails">×</button>
        </header>

        <div class="document-dialog-summary">
          <span>切分规则</span>
          <strong>每段最多 500 字符，相邻片段保留 80 字符重叠</strong>
          <p>{{ selectedDocument.preview }}</p>
        </div>

        <div class="chunk-list">
          <div v-if="isLoadingDocumentDetails" class="document-empty">正在读取文档切分结果...</div>
          <div v-else-if="documentDetailsError" class="document-error">{{ documentDetailsError }}</div>
          <div v-else-if="!selectedDocumentChunks.length" class="document-empty">该文档暂无切分结果。</div>
          <article v-for="chunk in selectedDocumentChunks" v-else :key="chunk.id" class="chunk-card">
            <div class="chunk-card-header">
              <strong>Chunk {{ chunk.index }}</strong>
              <span>{{ chunk.charCount }} 字符 · 位置 {{ chunk.startOffset }}-{{ chunk.endOffset }}</span>
            </div>
            <p>{{ chunk.content }}</p>
          </article>
        </div>
      </section>
    </div>
  </div>
</template>
