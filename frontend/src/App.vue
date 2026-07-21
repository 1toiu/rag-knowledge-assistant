<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from "vue";

const apiBaseUrl = "http://127.0.0.1:8080";

const backendStatus = ref("checking");
const backendMessage = ref("æ­£åœ¨è¿žæŽ¥åŽç«¯æœåŠ¡");
const chatModel = ref("deepseek-v4-flash");
const question = ref("");
const lastQuestion = ref("æ€»ç»“ä¸€ä¸‹çŸ¥è¯†åº“é‡Œçš„ä¸»è¦å†…å®¹ã€‚");
const chatAnswer = ref("è¿™é‡Œä¼šå±•ç¤ºåŽç«¯è¿”å›žçš„å›žç­”ã€‚ç‚¹å‡»å‘é€åŽä¼šç”¨çœŸå®žå“åº”æ›¿æ¢è¿™æ®µå†…å®¹ã€‚");
const answerStatus = ref("ç­‰å¾…æé—®");
const chatCitations = ref([]);
const isSending = ref(false);
const isRetrieving = ref(false);
const isVectorRetrieving = ref(false);
const fileInputRef = ref(null);
const isUploading = ref(false);
const isLoadingDocuments = ref(false);
const deletingDocumentId = ref("");
const uploadMessage = ref("æ”¯æŒ TXTã€MDã€Markdownï¼Œå•ä¸ªæ–‡ä»¶ä¸è¶…è¿‡ 5MB");
const documents = ref([]);
const retrievalMode = ref("å…³é”®è¯æ£€ç´¢");
const activePage = ref("chat");
const retrievalRecords = ref([]);
const chatHistory = ref([]);
const isLoadingHistory = ref(false);
const isClearingHistory = ref(false);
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

const navItems = [
  {
    key: "library",
    icon: "DB",
    label: "çŸ¥è¯†åº“",
    eyebrow: "Knowledge Base",
    title: "çŸ¥è¯†åº“",
    description: "ç®¡ç†æ–‡æ¡£ã€æŸ¥çœ‹ chunk è§„æ¨¡ï¼Œå¹¶æ ¸å¯¹æ•°æ®åº“é‡Œçš„æŒä¹…åŒ–ç»“æžœã€‚",
  },
  {
    key: "chat",
    icon: "AI",
    label: "æ™ºèƒ½é—®ç­”",
    eyebrow: "RAG Chat",
    title: "æ™ºèƒ½é—®ç­”",
    description: "å›´ç»•ä¸Šä¼ æ–‡æ¡£è¿›è¡Œæ£€ç´¢ã€é—®ç­”å’Œå¼•ç”¨æ¥æºå±•ç¤ºã€‚",
  },
  {
    key: "logs",
    icon: "LG",
    label: "æ£€ç´¢è®°å½•",
    eyebrow: "Retrieval Logs",
    title: "æ£€ç´¢è®°å½•",
    description: "å¯¹æ¯”å…³é”®è¯æ£€ç´¢ä¸Žå‘é‡æ£€ç´¢ç»“æžœï¼Œè¾…åŠ©æ¼”ç¤ºå’ŒæŽ’æŸ¥ã€‚",
  },
  {
    key: "settings",
    icon: "ST",
    label: "ç³»ç»Ÿè®¾ç½®",
    eyebrow: "Settings",
    title: "ç³»ç»Ÿè®¾ç½®",
    description: "æŸ¥çœ‹åŽç«¯ã€æ¨¡åž‹ã€æ•°æ®åº“ä¸Žéƒ¨ç½²æ–¹å¼ç­‰çŽ¯å¢ƒé…ç½®ã€‚",
  },
];

const activeNav = computed(
  () => navItems.find((item) => item.key === activePage.value) ?? navItems[1],
);

const headerSearchActions = computed(() => {
  const pageActions = navItems.map((item) => ({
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
    description: `${record.type}æ£€ç´¢ Â· ${record.matchedCount} å‘½ä¸­`,
    meta: "Log",
    pageKey: "logs",
  }));

  const historyActions = chatHistory.value.slice(0, 4).map((history) => ({
    id: `history-${history.id}`,
    kind: "history",
    label: history.question,
    description: `${history.model} Â· ${history.citationCount} ä¸ªå¼•ç”¨`,
    meta: "History",
    pageKey: "chat",
    history,
  }));

  const citationActions = chatCitations.value.slice(0, 3).map((citation, index) => ({
    id: `citation-${citation.chunkId ?? index}`,
    kind: "citation",
    label: citation.fileName,
    description: `chunk-${citation.chunkIndex} Â· score ${citation.score ?? "-"}`,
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
  if (backendStatus.value === "online") return "åŽç«¯åœ¨çº¿";
  if (backendStatus.value === "offline") return "åŽç«¯ç¦»çº¿";
  return "æ£€æŸ¥ä¸­";
});

const totalChunks = computed(() =>
  documents.value.reduce((sum, document) => sum + document.chunkCount, 0),
);

const totalCharacters = computed(() =>
  documents.value.reduce((sum, document) => sum + document.charCount, 0),
);

const latestDocument = computed(() => documents.value[0]);

function formatTime(value) {
  if (!value) return "æœªçŸ¥æ—¶é—´";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "æœªçŸ¥æ—¶é—´";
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
    topFileName: matches[0]?.fileName || "æœªå‘½ä¸­",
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
  activePage.value = pageKey;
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
    question.value = `æ ¹æ® ${action.label} çš„ç›¸å…³ç‰‡æ®µå›žç­”é—®é¢˜`;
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
  backendMessage.value = "æ­£åœ¨è¿žæŽ¥åŽç«¯æœåŠ¡";

  try {
    const response = await fetch(`${apiBaseUrl}/api/health`);
    if (!response.ok) throw new Error(`HTTP ${response.status}`);

    const result = await response.json();
    backendStatus.value = result?.data?.status === "UP" ? "online" : "offline";
    backendMessage.value = `${result?.data?.service ?? "backend"} Â· ${result?.data?.status ?? "UNKNOWN"}`;
  } catch (error) {
    backendStatus.value = "offline";
    backendMessage.value = error instanceof Error ? error.message : "è¿žæŽ¥å¤±è´¥";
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
    uploadMessage.value = error instanceof Error
      ? `åŠ è½½æ–‡æ¡£å¤±è´¥ï¼š${error.message}`
      : "åŠ è½½æ–‡æ¡£å¤±è´¥";
  } finally {
    isLoadingDocuments.value = false;
  }
}

async function sendQuestion() {
  const trimmedQuestion = question.value.trim();
  if (!trimmedQuestion || isSending.value) return;

  isSending.value = true;
  lastQuestion.value = trimmedQuestion;
  answerStatus.value = "æ­£åœ¨ç”Ÿæˆå›žç­”";
  chatAnswer.value = "åŽç«¯æ­£åœ¨è¯·æ±‚å¤§æ¨¡åž‹ï¼Œè¯·ç¨ç­‰...";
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

    chatAnswer.value = result?.data?.answer || "åŽç«¯æ²¡æœ‰è¿”å›žå›žç­”å†…å®¹";
    chatCitations.value = result?.data?.citations || [];
    retrievalMode.value = "RAG å›žç­”";
    answerStatus.value = `å›žç­”å®Œæˆ Â· ${result?.data?.model ?? chatModel.value}`;
    await loadChatHistory();
  } catch (error) {
    chatAnswer.value = error instanceof Error ? `è¯·æ±‚å¤±è´¥ï¼š${error.message}` : "è¯·æ±‚å¤±è´¥";
    chatCitations.value = [];
    answerStatus.value = "ç”Ÿæˆå¤±è´¥";
  } finally {
    isSending.value = false;
  }
}

async function debugRetrieval() {
  const trimmedQuestion = question.value.trim();
  if (!trimmedQuestion || isRetrieving.value) return;

  isRetrieving.value = true;
  retrievalMode.value = "å…³é”®è¯æ£€ç´¢";
  lastQuestion.value = trimmedQuestion;
  answerStatus.value = "æ­£åœ¨æ£€ç´¢çŸ¥è¯†åº“";
  chatAnswer.value = "æ­£åœ¨ä»Žå·²ä¸Šä¼ æ–‡æ¡£çš„ chunks ä¸­æŸ¥æ‰¾ç›¸å…³ç‰‡æ®µï¼Œä¸ä¼šè°ƒç”¨ DeepSeekã€‚";
  chatCitations.value = [];

  try {
    const response = await fetch(`${apiBaseUrl}/api/retrieval/debug`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ question: trimmedQuestion, topK: topK.value }),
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
    addRetrievalRecord("å…³é”®è¯", trimmedQuestion, chatCitations.value);
    answerStatus.value = `æ£€ç´¢å®Œæˆ Â· å‘½ä¸­ ${result?.data?.matchedCount ?? matches.length} ä¸ª chunk`;
    chatAnswer.value = matches.length
      ? "ä¸‹é¢æ˜¯æœ¬æ¬¡å…³é”®è¯æ£€ç´¢å‘½ä¸­çš„çŸ¥è¯†åº“ç‰‡æ®µã€‚å¦‚æžœè¿™äº›ç‰‡æ®µå’Œé—®é¢˜ç›¸å…³ï¼Œå†è°ƒç”¨å¤§æ¨¡åž‹å›žç­”ä¼šæ›´å¯é ã€‚"
      : "æ²¡æœ‰å‘½ä¸­ç›¸å…³ chunkã€‚å¯ä»¥æ¢ä¸€ç§é—®æ³•ï¼Œæˆ–ä¸Šä¼ åŒ…å«ç›¸å…³å†…å®¹çš„æ–‡æ¡£ã€‚";
  } catch (error) {
    chatAnswer.value = error instanceof Error ? `æ£€ç´¢å¤±è´¥ï¼š${error.message}` : "æ£€ç´¢å¤±è´¥";
    chatCitations.value = [];
    answerStatus.value = "æ£€ç´¢å¤±è´¥";
  } finally {
    isRetrieving.value = false;
  }
}

async function debugVectorRetrieval() {
  const trimmedQuestion = question.value.trim();
  if (!trimmedQuestion || isVectorRetrieving.value) return;

  isVectorRetrieving.value = true;
  retrievalMode.value = "å‘é‡æ£€ç´¢";
  lastQuestion.value = trimmedQuestion;
  answerStatus.value = "æ­£åœ¨è°ƒç”¨ Python embedding æœåŠ¡";
  chatAnswer.value = "æ­£åœ¨æŠŠé—®é¢˜å’Œ chunks è½¬æˆå‘é‡ï¼Œå¹¶ç”¨ä½™å¼¦ç›¸ä¼¼åº¦è®¡ç®— Top-Kï¼Œä¸ä¼šè°ƒç”¨ DeepSeekã€‚";
  chatCitations.value = [];

  try {
    const response = await fetch(`${apiBaseUrl}/api/retrieval/vector-debug`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ question: trimmedQuestion, topK: topK.value }),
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
    addRetrievalRecord("å‘é‡", trimmedQuestion, chatCitations.value, {
      scannedChunkCount: result?.data?.scannedChunkCount,
      dimension: result?.data?.dimension,
    });
    answerStatus.value = `å‘é‡æ£€ç´¢å®Œæˆ Â· æ‰«æ ${result?.data?.scannedChunkCount ?? 0} ä¸ª chunk Â· ç»´åº¦ ${result?.data?.dimension ?? "-"}`;
    chatAnswer.value = matches.length
      ? "ä¸‹é¢æ˜¯å‘é‡æ£€ç´¢å‘½ä¸­çš„ç‰‡æ®µã€‚score è¡¨ç¤ºé—®é¢˜å‘é‡å’Œ chunk å‘é‡çš„ä½™å¼¦ç›¸ä¼¼åº¦ï¼Œè¶ŠæŽ¥è¿‘ 1 è¡¨ç¤ºè¶Šç›¸ä¼¼ã€‚"
      : "å‘é‡æ£€ç´¢æ²¡æœ‰è¿”å›žç»“æžœã€‚è¯·ç¡®è®¤å·²ä¸Šä¼ æ–‡æ¡£ï¼Œå¹¶ä¸” Python embedding æœåŠ¡æ­£åœ¨è¿è¡Œã€‚";
  } catch (error) {
    chatAnswer.value = error instanceof Error
      ? `å‘é‡æ£€ç´¢å¤±è´¥ï¼š${error.message}`
      : "å‘é‡æ£€ç´¢å¤±è´¥";
    chatCitations.value = [];
    answerStatus.value = "å‘é‡æ£€ç´¢å¤±è´¥";
  } finally {
    isVectorRetrieving.value = false;
  }
}

function openFilePicker() {
  fileInputRef.value?.click();
}

async function openDocumentDetails(document) {
  selectedDocument.value = document;
  selectedDocumentChunks.value = [];
  documentDetailsError.value = "";
  isLoadingDocumentDetails.value = true;

  try {
    const response = await fetch(`${apiBaseUrl}/api/documents/${document.documentId}/chunks`);
    const result = await response.json();
    if (!response.ok || result?.success === false) {
      throw new Error(result?.message || `HTTP ${response.status}`);
    }

    selectedDocumentChunks.value = result?.data || [];
  } catch (error) {
    documentDetailsError.value = error instanceof Error
      ? `åŠ è½½åˆ‡åˆ†ç»“æžœå¤±è´¥ï¼š${error.message}`
      : "åŠ è½½åˆ‡åˆ†ç»“æžœå¤±è´¥";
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

async function loadChatHistory() {
  isLoadingHistorßo5¶‰žËkºwµçeÍUÁ±½…‘¥¹œ€ü€‹’â+’òƒ’â´ˆ€è€‹’â+’òƒšZš†Œˆõô(€€€€€€€€€€€€€€ð½‰ÕÑÑ½¸ø(€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€ð½‘¥Øø((€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰ÕÁ±½…µµ•ÍÍ…”ˆùíìÕÁ±½…‘5•ÍÍ…”õôð½‘¥Øø((€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰µ•ÑÉ¥Ìˆø(€€€€€€€€€€€€ñ‘¥Øø(€€€€€€€€€€€€€€ñÍÁ…¸ûšZš†šVÀð½ÍÁ…¸ø(€€€€€€€€€€€€€€ñÍÑÉ½¹œùíì‘½Õµ•¹ÑÌ¹±•¹Ñ õôð½ÍÑÉ½¹œø(€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€ñ‘¥Øø(€€€€€€€€€€€€€€ñÍÁ…¸ù¡Õ¹­Ìð½ÍÁ…¸ø(€€€€€€€€€€€€€€ñÍÑÉ½¹œùíìÑ½Ñ…±¡Õ¹­Ìõôð½ÍÑÉ½¹œø(€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€ñ‘¥Øø(€€€€€€€€€€€€€€ñÍÁ…¸ûšï–¶_ž²˜ð½ÍÁ…¸ø(€€€€€€€€€€€€€€ñÍÑÉ½¹œùíìÑ½Ñ…±¡…É…Ñ•ÉÌõôð½ÍÑÉ½¹œø(€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€ð½‘¥Øø((€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰‘½Õµ•¹Ðµ±¥ÍÐˆø(€€€€€€€€€€€€ñ‘¥ØØµ¥˜ô‰¥Í1½…‘¥¹½Õµ•¹ÑÌˆ±…ÍÌô‰‘½Õµ•¹Ðµ•µÁÑäˆûš¶–r£–*ƒ¢ö÷šZš†–"_¢† ¸¸¸ð½‘¥Øø(€€€€€€€€€€€€ñ‘¥ØØµ•±Í”µ¥˜ôˆ…‘½Õµ•¹ÑÌ¹±•¹Ñ ˆ±…ÍÌô‰‘½Õµ•¹Ðµ•µÁÑäˆø(€€€€€€€€€€€€€ƒ¢þcšÊ‡šr'šZš†Ž–#’â+’òƒ’â’â¨5…É­‘½Ý¸ƒš"XQaPƒšZ’îÛŽ(€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€ñ…ÉÑ¥±”(€€€€€€€€€€€€€Øµ™½Èô‰‘½Œ¥¸‘½Õµ•¹ÑÌˆ(€€€€€€€€€€€€€Øµ•±Í”(€€€€€€€€€€€€€€é­•äô‰‘½Œ¹‘½Õµ•¹Ñ%ˆ(€€€€€€€€€€€€€±…ÍÌô‰‘½Õµ•¹ÐµÉ½Üˆ(€€€€€€€€€€€€ø(€€€€€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰™¥±”µÑåÁ”ˆ€é±…ÍÌô‰‘½Œ¹•áÑ•¹Í¥½¸ˆùíì‘½Œ¹ÑåÁ”õôð½‘¥Øø(€€€€€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰™¥±”µµ…¥¸ˆø(€€€€€€€€€€€€€€€€ñÍÑÉ½¹œùíì‘½Œ¹™¥±•9…µ”õôð½ÍÑÉ½¹œø(€€€€€€€€€€€€€€€€ñÍÁ…¸ùíì‘½Œ¹ÕÁ‘…Ñ•‘Ðõôƒ
Üíì‘½Œ¹¡…É½Õ¹Ðõôƒ–¶_ž²˜ƒ
Üíì‘½Œ¹¡Õ¹­½Õ¹Ðõô¡Õ¹­Ìð½ÍÁ…¸ø(€€€€€€€€€€€€€€€€ñÍµ…±°ùíì‘½Œ¹ÁÉ•Ù¥•Üõôð½Íµ…±°ø(€€€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰‘½Õµ•¹Ðµ…Ñ¥½¹Ìˆø(€€€€€€€€€€€€€€€€ñÍÁ…¸±…ÍÌô‰ÍÑ…ÑÕÌˆû–ÞË¢žšz@ð½ÍÁ…¸ø(€€€€€€€€€€€€€€€€ñ‰ÕÑÑ½¸(€€€€€€€€€€€€€€€€€ÑåÁ”ô‰‰ÕÑÑ½¸ˆ(€€€€€€€€€€€€€€€€€±…ÍÌô‰Í•½¹‘…Éäµ‰ÕÑÑ½¸½µÁ…Ðµ‰ÕÑÑ½¸ˆ(€€€€€€€€€€€€€€€€€±¥¬ô‰½Á•¹½Õµ•¹Ñ•Ñ…¥±Ì¡‘½Œ¤ˆ(€€€€€€€€€€€€€€€€ø(€€€€€€€€€€€€€€€€€ƒš~—žr,¡Õ¹­Ì(€€€€€€€€€€€€€€€€ð½‰ÕÑÑ½¸ø(€€€€€€€€€€€€€€€€ñ‰ÕÑÑ½¸(€€€€€€€€€€€€€€€€€ÑåÁ”ô‰‰ÕÑÑ½¸ˆ(€€€€€€€€€€€€€€€€€±…ÍÌô‰‘…¹•Èµ‰ÕÑÑ½¸ˆ(€€€€€€€€€€€€€€€€€€é‘¥Í…‰±•ô‰‘•±•Ñ¥¹½Õµ•¹Ñ%€ôôô‘½Œ¹‘½Õµ•¹Ñ%ˆ(€€€€€€€€€€€€€€€€€±¥¬ô‰‘•±•Ñ•½Õµ•¹Ð¡‘½Œ¤ˆ(€€€€€€€€€€€€€€€€ø(€€€€€€€€€€€€€€€€€íì‘•±•Ñ¥¹½Õµ•¹Ñ%€ôôô‘½Œ¹‘½Õµ•¹Ñ%€ü€‹–"ƒ¦f“’â´ˆ€è€‹–"ƒ¦fˆõô(€€€€€€€€€€€€€€€€ð½‰ÕÑÑ½¸ø(€€€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€ð½…ÉÑ¥±”ø(€€€€€€€€€€ð½‘¥Øø(€€€€€€€€ð½Í•Ñ¥½¸ø((€€€€€€€€ñÍ•Ñ¥½¸±…ÍÌô‰Á…¹•°Å„µÁ…¹•°ˆø(€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰Á…¹•°µ¡•…‘¥¹œ½µÁ…Ðˆø(€€€€€€€€€€€€ñ‘¥Øø(€€€€€€€€€€€€€€ñÀ±…ÍÌô‰•å•‰É½ÜˆùI¡…Ðð½Àø(€€€€€€€€€€€€€€ñ Èûšfë¢÷¦^»ž¶Pð½ Èø(€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰É…œµ½¹ÑÉ½±Ìˆø(€€€€€€€€€€€€€€ñ±…‰•°ø(€€€€€€€€€€€€€€€ƒ¢Â¢¾TQ½Àµ,(€€€€€€€€€€€€€€€€ñ¥¹ÁÕÐØµµ½‘•°ô‰Ñ½Á,ˆÑåÁ”ô‰É…¹”ˆµ¥¸ôˆÄˆµ…àôˆÄÀˆ€¼ø(€€€€€€€€€€€€€€€€ñÍÑÉ½¹œùíìÑ½Á,õôð½ÍÑÉ½¹œø(€€€€€€€€€€€€€€ð½±…‰•°ø(€€€€€€€€€€€€€€ñÍÁ…¸±…ÍÌô‰É•ÑÉ¥•Ù…°µ‰…‘”ˆû¦^»ž¶S’âï¦Nû¢Þ¿¾òk–Ï¦R»¢¾7šŽžÒˆð½ÍÁ…¸ø(€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€ð½‘¥Øø((€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰¡…ÐµÑ¡É•…ˆø(€€€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰µ•ÍÍ…”ÕÍ•Èµµ•ÍÍ…”ˆø(€€€€€€€€€€€€€íì±…ÍÑEÕ•ÍÑ¥½¸õô(€€€€€€€€€€€€ð½‘¥Øø((€€€€€€€€€€€€ñ…ÉÑ¥±”±…ÍÌô‰…¹ÍÝ•Èµ…Éˆø(€€€€€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰…¹ÍÝ•Èµ¡•…‘•Èˆø(€€€€€€€€€€€€€€€€ñÍÑÉ½¹œù$ƒ–n{ž¶Pð½ÍÑÉ½¹œø(€€€€€€€€€€€€€€€€ñÍÁ…¸ùíì…¹ÍÝ•ÉMÑ…ÑÕÌõôð½ÍÁ…¸ø(€€€€€€€€€€€€€€ð½‘¥Øø((€€€€€€€€€€€€€€ñÀ±…ÍÌô‰…¹ÍÝ•ÈµÑ•áÐˆùíì¡…Ñ¹ÍÝ•Èõôð½Àø((€€€€€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰Í½ÕÉ•Ìˆø(€€€€€€€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰Í½ÕÉ”µÑ¥Ñ±”ˆø(€€€€€€€€€€€€€€€€€ƒ–òWžR£šv—šê@(€€€€€€€€€€€€€€€€€€ñÍÁ…¸ùíìÉ•ÑÉ¥•Ù…±5½‘”õôð½ÍÁ…¸ø(€€€€€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€€€€€ñ‘¥ØØµ¥˜ôˆ…¡…Ñ¥Ñ…Ñ¥½¹Ì¹±•¹Ñ ˆ±…ÍÌô‰Í½ÕÉ”µ•µÁÑäˆø(€€€€€€€€€€€€€€€€€ƒ–öO–&7–n{ž¶Sšjšr«žîG–ºkž~—¢¾–êO–òWžR£¾ò3’â+’òƒšZš†–æÛšŽžÒ‹–B;’òk–ÆWž’ëžr–º{šv—šêCŽ(€€€€€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€€€€€ñ‘¥Ø(€€€€€€€€€€€€€€€€€Øµ™½Èô‰¥Ñ…Ñ¥½¸¥¸¡…Ñ¥Ñ…Ñ¥½¹Ìˆ(€€€€€€€€€€€€€€€€€€é­•äô‰€‘í¥Ñ…Ñ¥½¸¹¡Õ¹­%€üü¥Ñ…Ñ¥½¸¹™¥±•9…µ•ô´‘í¥Ñ…Ñ¥½¸¹¡Õ¹­%¹‘•áõ€ˆ(€€€€€€€€€€€€€€€€€±…ÍÌô‰Í½ÕÉ”µ¥Ñ•´ˆ(€€€€€€€€€€€€€€€€€€é±…ÍÌô‰ìÙ•Ñ½Èè¥Ñ…Ñ¥½¸¹µ½‘”€ôôô€Ù•Ñ½Èœôˆ(€€€€€€€€€€€€€€€€ø(€€€€€€€€€€€€€€€€€€ñÍÑÉ½¹œùíì¥Ñ…Ñ¥½¸¹™¥±•9…µ”õô€¡Õ¹¬µíì¥Ñ…Ñ¥½¸¹¡Õ¹­%¹‘•àõôð½ÍÑÉ½¹œø(€€€€€€€€€€€€€€€€€€ñÍÁ…¸ùíì¥Ñ…Ñ¥½¸¹ÁÉ•Ù¥•Üõôð½ÍÁ…¸ø(€€€€€€€€€€€€€€€€€€ñ•´ùÍ½É”íì¥Ñ…Ñ¥½¸¹Í½É”õôð½•´ø(€€€€€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€ð½…ÉÑ¥±”ø(€€€€€€€€€€ð½‘¥Øø((€€€€€€€€€€ñ™½É´±…ÍÌô‰¡…Ðµ¥¹ÁÕÐˆÍÕ‰µ¥Ð¹ÁÉ•Ù•¹Ðô‰Í•¹‘EÕ•ÍÑ¥½¸ˆø(€€€€€€€€€€€€ñ¥¹ÁÕÐ(€€€€€€€€€€€€€Øµµ½‘•°ô‰ÅÕ•ÍÑ¥½¸ˆ(€€€€€€€€€€€€€…É¥„µ±…‰•°ô‹¢úO–—¦^»¦Š`ˆ(€€€€€€€€€€€€€Á±…•¡½±‘•Èô‹žR£’â'–>—¢¾w¢ž¦(Iƒžjš‚ã–þšÖž¢/Žˆ(€€€€€€€€€€€€¼ø(€€€€€€€€€€€€ñ‰ÕÑÑ½¸(€€€€€€€€€€€€€ÑåÁ”ô‰‰ÕÑÑ½¸ˆ(€€€€€€€€€€€€€±…ÍÌô‰Í•½¹‘…Éäµ‰ÕÑÑ½¸ˆ(€€€€€€€€€€€€€€é‘¥Í…‰±•ô‰¥ÍI•ÑÉ¥•Ù¥¹œñð¥ÍY•Ñ½ÉI•ÑÉ¥•Ù¥¹œñð¥ÍM•¹‘¥¹œˆ(€€€€€€€€€€€€€±¥¬ô‰‘•‰ÕI•ÑÉ¥•Ù…°ˆ(€€€€€€€€€€€€ø(€€€€€€€€€€€€€íì¥ÍI•ÑÉ¥•Ù¥¹œ€ü€‹šŽžÒ‹’â´ˆ€è€‹–>«šŽžÒˆˆõô(€€€€€€€€€€€€ð½‰ÕÑÑ½¸ø(€€€€€€€€€€€€ñ‰ÕÑÑ½¸(€€€€€€€€€€€€€ÑåÁ”ô‰‰ÕÑÑ½¸ˆ(€€€€€€€€€€€€€±…ÍÌô‰Í•½¹‘…Éäµ‰ÕÑÑ½¸Ù•Ñ½Èµ‰ÕÑÑ½¸ˆ(€€€€€€€€€€€€€€é‘¥Í…‰±•ô‰¥ÍI•ÑÉ¥•Ù¥¹œñð¥ÍY•Ñ½ÉI•ÑÉ¥•Ù¥¹œñð¥ÍM•¹‘¥¹œˆ(€€€€€€€€€€€€€±¥¬ô‰‘•‰ÕY•Ñ½ÉI•ÑÉ¥•Ù…°ˆ(€€€€€€€€€€€€ø(€€€€€€€€€€€€€íì¥ÍY•Ñ½ÉI•ÑÉ¥•Ù¥¹œ€ü€‹–BG¦?’â´ˆ€è€‹–BG¦?šŽžÒˆˆõô(€€€€€€€€€€€€ð½‰ÕÑÑ½¸ø(€€€€€€€€€€€€ñ‰ÕÑÑ½¸ÑåÁ”ô‰ÍÕ‰µ¥Ðˆ±…ÍÌô‰ÁÉ¥µ…Éäµ‰ÕÑÑ½¸ˆ€é‘¥Í…‰±•ô‰¥ÍM•¹‘¥¹œˆø(€€€€€€€€€€€€€íì¥ÍM•¹‘¥¹œ€ü€‹–>G¦’â´ˆ€è€‹–>G¦ˆõô(€€€€€€€€€€€€ð½‰ÕÑÑ½¸ø(€€€€€€€€€€ð½™½É´ø(€€€€€€€€ð½Í•Ñ¥½¸ø(€€€€€€ð½Í•Ñ¥½¸ø((€€€€€€ñÍ•Ñ¥½¸Øµ•±Í”µ¥˜ô‰…Ñ¥Ù•A…”€ôôô€±¥‰É…Éäœˆ±…ÍÌô‰Á…”µ½¹Ñ•¹Ðˆø(€€€€€€€€ñ‘¥Ø±…ÍÌô‰Á…”µ¡•É¼ˆø(€€€€€€€€€€ñÀ±…ÍÌô‰•å•‰É½Üˆùíì…Ñ¥Ù•9…Ø¹•å•‰É½Üõôð½Àø(€€€€€€€€€€ñ Äùíì…Ñ¥Ù•9…Ø¹Ñ¥Ñ±”õôð½ Äø(€€€€€€€€€€ñÍÁ…¸ùíì…Ñ¥Ù•9…Ø¹‘•ÍÉ¥ÁÑ¥½¸õôð½ÍÁ…¸ø(€€€€€€€€ð½‘¥Øø((€€€€€€€€ñ‘¥Ø±…ÍÌô‰ÍÕµµ…ÉäµÉ¥ˆø(€€€€€€€€€€ñ‘¥Øø(€€€€€€€€€€€€ñÍÁ…¸ûšZš†šïšVÀð½ÍÁ…¸ø(€€€€€€€€€€€€ñÍÑÉ½¹œùíì‘½Õµ•¹ÑÌ¹±•¹Ñ õôð½ÍÑÉ½¹œø(€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€ñ‘¥Øø(€€€€€€€€€€€€ñÍÁ…¸ù¡Õ¹¬ƒšïšVÀð½ÍÁ…¸ø(€€€€€€€€€€€€ñÍÑÉ½¹œùíìÑ½Ñ…±¡Õ¹­Ìõôð½ÍÑÉ½¹œø(€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€ñ‘¥Øø(€€€€€€€€€€€€ñÍÁ…¸û–¶_ž²›šï¦<ð½ÍÁ…¸ø(€€€€€€€€€€€€ñÍÑÉ½¹œùíìÑ½Ñ…±¡…É…Ñ•ÉÌõôð½ÍÑÉ½¹œø(€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€ñ‘¥Øø(€€€€€€€€€€€€ñÍÁ…¸ûšršZÃšZš†Œð½ÍÁ…¸ø(€€€€€€€€€€€€ñÍÑÉ½¹œùíì±…Ñ•ÍÑ½Õµ•¹Ðü¹™¥±•9…µ”ñð€‹šjš^€ˆõôð½ÍÑÉ½¹œø(€€€€€€€€€€ð½‘¥Øø(€€€€€€€€ð½‘¥Øø((€€€€€€€€ñÍ•Ñ¥½¸±…ÍÌô‰Á…¹•°Á…”µÁ…¹•°ˆø(€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰Á…¹•°µ¡•…‘¥¹œˆø(€€€€€€€€€€€€ñ‘¥Øø(€€€€€€€€€€€€€€ñÀ±…ÍÌô‰•å•‰É½Üˆù½Õµ•¹ÑÌð½Àø(€€€€€€€€€€€€€€ñ ÈûšZš†šâ–6Tð½ Èø(€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€ñ‰ÕÑÑ½¸±…ÍÌô‰ÁÉ¥µ…Éäµ‰ÕÑÑ½¸ˆÑåÁ”ô‰‰ÕÑÑ½¸ˆ€é‘¥Í…‰±•ô‰¥ÍUÁ±½…‘¥¹œˆ±¥¬ô‰½Á•¹¥±•A¥­•Èˆø(€€€€€€€€€€€€€íì¥ÍUÁ±½…‘¥¹œ€ü€‹’â+’òƒ’â´ˆ€è€‹’â+’òƒšZš†Œˆõô(€€€€€€€€€€€€ð½‰ÕÑÑ½¸ø(€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰‘½Õµ•¹Ðµ±¥ÍÐˆø(€€€€€€€€€€€€ñ‘¥ØØµ¥˜ôˆ…‘½Õµ•¹ÑÌ¹±•¹Ñ ˆ±…ÍÌô‰‘½Õµ•¹Ðµ•µÁÑäˆûšjš^ƒšZš†Žð½‘¥Øø(€€€€€€€€€€€€ñ…ÉÑ¥±”Øµ™½Èô‰‘½Œ¥¸‘½Õµ•¹ÑÌˆØµ•±Í”€é­•äô‰‘½Œ¹‘½Õµ•¹Ñ%ˆ±…ÍÌô‰‘½Õµ•¹ÐµÉ½ÜÝ¥‘”ˆø(€€€€€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰™¥±”µÑåÁ”ˆ€é±…ÍÌô‰‘½Œ¹•áÑ•¹Í¥½¸ˆùíì‘½Œ¹ÑåÁ”õôð½‘¥Øø(€€€€€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰™¥±”µµ…¥¸ˆø(€€€€€€€€€€€€€€€€ñÍÑÉ½¹œùíì‘½Œ¹™¥±•9…µ”õôð½ÍÑÉ½¹œø(€€€€€€€€€€€€€€€€ñÍÁ…¸ù%íì‘½Œ¹‘½Õµ•¹Ñ%õôð½ÍÁ…¸ø(€€€€€€€€€€€€€€€€ñÍµ…±°ùíì‘½Œ¹ÁÉ•Ù¥•Üõôð½Íµ…±°ø(€€€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰‘½Õµ•¹Ðµ…Ñ¥½¹Ì±¥‰É…Éäµ…Ñ¥½¹Ìˆø(€€€€€€€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰‘½Õµ•¹Ðµµ•Ñ„ˆø(€€€€€€€€€€€€€€€€€€ñÍÁ…¸ùíì‘½Œ¹ÕÁ‘…Ñ•‘Ðõôð½ÍÁ…¸ø(€€€€€€€€€€€€€€€€€€ñÍÑÉ½¹œùíì‘½Œ¹¡Õ¹­½Õ¹Ðõô¡Õ¹­Ìð½ÍÑÉ½¹œø(€€€€€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€€€€€ñ‰ÕÑÑ½¸(€€€€€€€€€€€€€€€€€±…ÍÌô‰Í•½¹‘…Éäµ‰ÕÑÑ½¸½µÁ…Ðµ‰ÕÑÑ½¸ˆ(€€€€€€€€€€€€€€€€€ÑåÁ”ô‰‰ÕÑÑ½¸ˆ(€€€€€€€€€€€€€€€€€±¥¬ô‰½Á•¹½Õµ•¹Ñ•Ñ…¥±Ì¡‘½Œ¤ˆ(€€€€€€€€€€€€€€€€ø(€€€€€€€€€€€€€€€€€ƒš~—žr/¢¾›š(€€€€€€€€€€€€€€€€ð½‰ÕÑÑ½¸ø(€€€€€€€€€€€€€€€€ñ‰ÕÑÑ½¸(€€€€€€€€€€€€€€€€€±…ÍÌô‰‘…¹•Èµ‰ÕÑÑ½¸ˆ(€€€€€€€€€€€€€€€€€ÑåÁ”ô‰‰ÕÑÑ½¸ˆ(€€€€€€€€€€€€€€€€€€é‘¥Í…‰±•ô‰‘•±•Ñ¥¹½Õµ•¹Ñ%€ôôô‘½Œ¹‘½Õµ•¹Ñ%ˆ(€€€€€€€€€€€€€€€€€±¥¬ô‰‘•±•Ñ•½Õµ•¹Ð¡‘½Œ¤ˆ(€€€€€€€€€€€€€€€€ø(€€€€€€€€€€€€€€€€€íì‘•±•Ñ¥¹½Õµ•¹Ñ%€ôôô‘½Œ¹‘½Õµ•¹Ñ%€ü€‹–"ƒ¦f“’â´ˆ€è€‹–"ƒ¦fˆõô(€€€€€€€€€€€€€€€€ð½‰ÕÑÑ½¸ø(€€€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€ð½…ÉÑ¥±”ø(€€€€€€€€€€ð½‘¥Øø(€€€€€€€€ð½Í•Ñ¥½¸ø(€€€€€€ð½Í•Ñ¥½¸ø((€€€€€€ñÍ•Ñ¥½¸Øµ•±Í”µ¥˜ô‰…Ñ¥Ù•A…”€ôôô€±½Ìœˆ±…ÍÌô‰Á…”µ½¹Ñ•¹Ðˆø(€€€€€€€€ñ‘¥Ø±…ÍÌô‰Á…”µ¡•É¼ˆø(€€€€€€€€€€ñÀ±…ÍÌô‰•å•‰É½Üˆùíì…Ñ¥Ù•9…Ø¹•å•‰É½Üõôð½Àø(€€€€€€€€€€ñ Äùíì…Ñ¥Ù•9…Ø¹Ñ¥Ñ±”õôð½ Äø(€€€€€€€€€€ñÍÁ…¸ùíì…Ñ¥Ù•9…Ø¹‘•ÍÉ¥ÁÑ¥½¸õôð½ÍÁ…¸ø(€€€€€€€€ð½‘¥Øø((€€€€€€€€ñÍ•Ñ¥½¸±…ÍÌô‰Á…¹•°Á…”µÁ…¹•°ˆø(€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰Á…¹•°µ¡•…‘¥¹œˆø(€€€€€€€€€€€€ñ‘¥Øø(€€€€€€€€€€€€€€ñÀ±…ÍÌô‰•å•‰É½Üˆù•‰Õœ!¥ÍÑ½Éäð½Àø(€€€€€€€€€€€€€€ñ Èûšr³š²‡¢Â¢¾W¢ºÃ–öTð½ Èø(€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€ñ‰ÕÑÑ½¸±…ÍÌô‰Í•½¹‘…Éäµ‰ÕÑÑ½¸ˆÑåÁ”ô‰‰ÕÑÑ½¸ˆ±¥¬ô‰É•ÑÉ¥•Ù…±I•½É‘Ì€ômtˆûšâž¦ë¢ºÃ–öTð½‰ÕÑÑ½¸ø(€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰É•½Éµ±¥ÍÐˆø(€€€€€€€€€€€€ñ‘¥ØØµ¥˜ôˆ…É•ÑÉ¥•Ù…±I•½É‘Ì¹±•¹Ñ ˆ±…ÍÌô‰‘½Õµ•¹Ðµ•µÁÑäˆø(€€€€€€€€€€€€€ƒšjš^ƒ¢ºÃ–öWŽ–n{–"Ãšfë¢÷¦^»ž¶S¦†×ž
ç–ïŠs–>«šŽžÒ‹Šwš"[Šs–BG¦?šŽžÒ‹Šw–B;¾ò3¢þg¦3’òk–ëž:Ã¢ºÃ–öWŽ(€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€ñ…ÉÑ¥±”Øµ™½Èô‰É•½É¥¸É•ÑÉ¥•Ù…±I•½É‘ÌˆØµ•±Í”€é­•äô‰É•½É¹¥ˆ±…ÍÌô‰É•½ÉµÉ½Üˆø(€€€€€€€€€€€€€€ñ‘¥Øø(€€€€€€€€€€€€€€€€ñÍÑÉ½¹œùíìÉ•½É¹ÑåÁ”õ÷šŽžÒˆð½ÍÑÉ½¹œø(€€€€€€€€€€€€€€€€ñÍÁ…¸ùíìÉ•½É¹É•…Ñ•‘Ðõôð½ÍÁ…¸ø(€€€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€€€ñÀùíìÉ•½É¹ÅÕ•Éäõôð½Àø(€€€€€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰É•½ÉµÍÑ…ÑÌˆø(€€€€€€€€€€€€€€€€ñÍÁ…¸û–F÷’â´íìÉ•½É¹µ…Ñ¡•‘½Õ¹Ðõôð½ÍÁ…¸ø(€€€€€€€€€€€€€€€€ñÍÁ…¸ùQ½ÀíìÉ•½É¹Ñ½Á¥±•9…µ”õôð½ÍÁ…¸ø(€€€€€€€€€€€€€€€€ñÍÁ…¸ùÍ½É”íìÉ•½É¹Ñ½ÁM½É”õôð½ÍÁ…¸ø(€€€€€€€€€€€€€€€€ñÍÁ…¸Øµ¥˜ô‰É•½É¹‘¥µ•¹Í¥½¸ˆûžîÓ–ê˜íìÉ•½É¹‘¥µ•¹Í¥½¸õôð½ÍÁ…¸ø(€€€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€ð½…ÉÑ¥±”ø(€€€€€€€€€€ð½‘¥Øø(€€€€€€€€ð½Í•Ñ¥½¸ø((€€€€€€€€ñÍ•Ñ¥½¸±…ÍÌô‰Á…¹•°Á…”µÁ…¹•°ˆø(€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰Á…¹•°µ¡•…‘¥¹œˆø(€€€€€€€€€€€€ñ‘¥Øø(€€€€€€€€€€€€€€ñÀ±…ÍÌô‰•å•‰É½Üˆù¡…Ð!¥ÍÑ½Éäð½Àø(€€€€€€€€€€€€€€ñ Èû¦^»ž¶S–:–>Èð½ Èø(€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰¡¥ÍÑ½Éäµ…Ñ¥½¹Ìˆø(€€€€€€€€€€€€€€ñ‰ÕÑÑ½¸±…ÍÌô‰Í•½¹‘…Éäµ‰ÕÑÑ½¸ˆÑåÁ”ô‰‰ÕÑÑ½¸ˆ±¥¬ô‰±½…‘¡…Ñ!¥ÍÑ½Éäˆû–"ßšZÀð½‰ÕÑÑ½¸ø(€€€€€€€€€€€€€€ñ‰ÕÑÑ½¸±…ÍÌô‰‘…¹•Èµ‰ÕÑÑ½¸ˆÑåÁ”ô‰‰ÕÑÑ½¸ˆ€é‘¥Í…‰±•ô‰¥Í±•…É¥¹!¥ÍÑ½Éäˆ±¥¬ô‰±•…É¡…Ñ!¥ÍÑ½Éäˆø(€€€€€€€€€€€€€€€íì¥Í±•…É¥¹!¥ÍÑ½Éä€ü€‹šâž¦ë’â´ˆ€è€‹šâž¦ë–:–>Èˆõô(€€€€€€€€€€€€€€ð½‰ÕÑÑ½¸ø(€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰É•½Éµ±¥ÍÐˆø(€€€€€€€€€€€€ñ‘¥ØØµ¥˜ô‰¥Í1½…‘¥¹!¥ÍÑ½Éäˆ±…ÍÌô‰‘½Õµ•¹Ðµ•µÁÑäˆûš¶–r£–*ƒ¢ö÷¦^»ž¶S–:–>È¸¸¸ð½‘¥Øø(€€€€€€€€€€€€ñ‘¥ØØµ•±Í”µ¥˜ôˆ…¡…Ñ!¥ÍÑ½Éä¹±•¹Ñ ˆ±…ÍÌô‰‘½Õµ•¹Ðµ•µÁÑäˆûšjš^ƒ¦^»ž¶S–:–>ËŽ–º3š"C’âš²‡–>G¦–B;¾ò3¢þg¦3’òk¢«–*£¢ºÃ–öW¦^»¦Šc–J3–n{ž¶SŽð½‘¥Øø(€€€€€€€€€€€€ñ‰ÕÑÑ½¸(€€€€€€€€€€€€€Øµ™½Èô‰¥Ñ•´¥¸¡…Ñ!¥ÍÑ½Éäˆ(€€€€€€€€€€€€€Øµ•±Í”(€€€€€€€€€€€€€€é­•äô‰¥Ñ•´¹¥ˆ(€€€€€€€€€€€€€±…ÍÌô‰¡¥ÍÑ½ÉäµÉ½Üˆ(€€€€€€€€€€€€€ÑåÁ”ô‰‰ÕÑÑ½¸ˆ(€€€€€€€€€€€€€±¥¬ô‰½Á•¹¡…Ñ!¥ÍÑ½Éä¡¥Ñ•´¤ˆ(€€€€€€€€€€€€ø(€€€€€€€€€€€€€€ñ‘¥Øø(€€€€€€€€€€€€€€€€ñÍÑÉ½¹œùíì¥Ñ•´¹ÅÕ•ÍÑ¥½¸õôð½ÍÑÉ½¹œø(€€€€€€€€€€€€€€€€ñÍÁ…¸ùíì¥Ñ•´¹É•…Ñ•‘Ñ1…‰•°õôð½ÍÁ…¸ø(€€€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€€€ñÀùíì¥Ñ•´¹…¹ÍÝ•Èõôð½Àø(€€€€€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰É•½ÉµÍÑ…ÑÌˆø(€€€€€€€€€€€€€€€€ñÍÁ…¸ùíì¥Ñ•´¹µ½‘•°õôð½ÍÁ…¸ø(€€€€€€€€€€€€€€€€ñÍÁ…¸ùíì¥Ñ•´¹¥Ñ…Ñ¥½¹½Õ¹Ðõôƒ’â«–òWžR ð½ÍÁ…¸ø(€€€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€ð½‰ÕÑÑ½¸ø(€€€€€€€€€€ð½‘¥Øø(€€€€€€€€ð½Í•Ñ¥½¸ø(€€€€€€ð½Í•Ñ¥½¸ø((€€€€€€ñÍ•Ñ¥½¸Øµ•±Í”±…ÍÌô‰Á…”µ½¹Ñ•¹Ðˆø(€€€€€€€€ñ‘¥Ø±…ÍÌô‰Á…”µ¡•É¼ˆø(€€€€€€€€€€ñÀ±…ÍÌô‰•å•‰É½Üˆùíì…Ñ¥Ù•9…Ø¹•å•‰É½Üõôð½Àø(€€€€€€€€€€ñ Äùíì…Ñ¥Ù•9…Ø¹Ñ¥Ñ±”õôð½ Äø(€€€€€€€€€€ñÍÁ…¸ùíì…Ñ¥Ù•9…Ø¹‘•ÍÉ¥ÁÑ¥½¸õôð½ÍÁ…¸ø(€€€€€€€€ð½‘¥Øø((€€€€€€€€ñ‘¥Ø±…ÍÌô‰Í•ÑÑ¥¹ÌµÉ¥ˆø(€€€€€€€€€€ñÍ•Ñ¥½¸±…ÍÌô‰Á…¹•°Í•ÑÑ¥¹ÌµÁ…¹•°ˆø(€€€€€€€€€€€€ñÀ±…ÍÌô‰•å•‰É½Üˆù	…­•¹ð½Àø(€€€€€€€€€€€€ñ Èû–B;ž®¿šr7–*„ð½ Èø(€€€€€€€€€€€€ñ‘°ø(€€€€€€€€€€€€€€ñ‘Ðù	…Í”UI0ð½‘Ðø(€€€€€€€€€€€€€€ñ‘ùíì…Á¥	…Í•UÉ°õôð½‘ø(€€€€€€€€€€€€€€ñ‘Ðûž*Ûšð½‘Ðø(€€€€€€€€€€€€€€ñ‘ùíìÍÑ…ÑÕÍ1…‰•°õôƒ
Üíì‰…­•¹‘5•ÍÍ…”õôð½‘ø(€€€€€€€€€€€€€€ñ‘Ðûš‚ã–þš:—–>Œð½‘Ðø(€€€€€€€€€€€€€€ñ‘ø½…Á¤½‘½Õµ•¹ÑÏŽ½…Á¤½¡…ÓŽ½…Á¤½É•ÑÉ¥•Ù…°½Ù•Ñ½Èµ‘•‰Õœð½‘ø(€€€€€€€€€€€€ð½‘°ø(€€€€€€€€€€ð½Í•Ñ¥½¸ø((€€€€€€€€€€ñÍ•Ñ¥½¸±…ÍÌô‰Á…¹•°Í•ÑÑ¥¹ÌµÁ…¹•°ˆø(€€€€€€€€€€€€ñÀ±…ÍÌô‰•å•‰É½Üˆù5½‘•°ð½Àø(€€€€€€€€€€€€ñ Èûš¢‡–z/šr7–*„ð½ Èø(€€€€€€€€€€€€ñ‘°ø(€€€€€€€€€€€€€€ñ‘Ðù114ð½‘Ðø(€€€€€€€€€€€€€€ñ‘ùíì¡…Ñ5½‘•°õôð½‘ø(€€€€€€€€€€€€€€ñ‘Ðùµ‰•‘‘¥¹œð½‘Ðø(€€€€€€€€€€€€€€ñ‘ùAåÑ¡½¸Í•ÉÙ¥”ƒ
Ü¡ÑÑÀè¼¼ÄÈÜ¸À¸À¸ÄèàÀÀÄð½‘ø(€€€€€€€€€€€€€€ñ‘Ðû–¾¦J—žº‡žBð½‘Ðø(€€€€€€€€€€€€€€ñ‘ùAM-}A%}-dƒ¦k¢þž:¿–Š–>c¦?šÎ£–”ð½‘ø(€€€€€€€€€€€€ð½‘°ø(€€€€€€€€€€ð½Í•Ñ¥½¸ø((€€€€€€€€€€ñÍ•Ñ¥½¸±…ÍÌô‰Á…¹•°Í•ÑÑ¥¹ÌµÁ…¹•°ˆø(€€€€€€€€€€€€ñÀ±…ÍÌô‰•å•‰É½Üˆù…Ñ…‰…Í”ð½Àø(€€€€€€€€€€€€ñ ÈûšVÃš6»–êLð½ Èø(€€€€€€€€€€€€ñ‘°ø(€€€€€€€€€€€€€€ñ‘Ðûšr³–rÃ–ò–>Dð½‘Ðø(€€€€€€€€€€€€€€ñ‘ù È™¥±”‘…Ñ…‰…Í”ð½‘ø(€€€€€€€€€€€€€€ñ‘Ðû¦v‹¢¾W–ÆWž’èð½‘Ðø(€€€€€€€€€€€€€€ñ‘ù5åME0ÁÉ½™¥±”ƒ
ÜÉ…}­¹½Ý±•‘”ð½‘ø(€€€€€€€€€€€€€€ñ‘Ðûš‚ã–þ¢† ð½‘Ðø(€€€€€€€€€€€€€€ñ‘ù‘½Õµ•¹ÑÏŽ‘½Õµ•¹Ñ}¡Õ¹­ÏŽ¡…Ñ}¡¥ÍÑ½ÉçŽ¡…Ñ}¡¥ÍÑ½Éå}¥Ñ…Ñ¥½¹Ìð½‘ø(€€€€€€€€€€€€ð½‘°ø(€€€€€€€€€€ð½Í•Ñ¥½¸ø((€€€€€€€€€€ñÍ•Ñ¥½¸±…ÍÌô‰Á…¹•°Í•ÑÑ¥¹ÌµÁ…¹•°ˆø(€€€€€€€€€€€€ñÀ±…ÍÌô‰•å•‰É½Üˆù•Á±½äð½Àø(€€€€€€€€€€€€ñ Èû¦£žöË¢¾Óšb8ð½ Èø(€€€€€€€€€€€€ñ‘°ø(€€€€€€€€€€€€€€ñ‘ÐûšòSž’ëšZçš† ð½‘Ðø(€€€€€€€€€€€€€€ñ‘ù±½Õ‘™±…É”QÕ¹¹•°ƒšjÓ¦rËšr³–rÃšr7–*„ð½‘ø(€€€€€€€€€€€€€€ñ‘ÐûžR’êŸšZçš† ð½‘Ðø(€€€€€€€€€€€€€€ñ‘ù1¥¹Õà€¬9¥¹à€¬MÁÉ¥¹œ	½½Ð)…È€¬AåÑ¡½¸ƒšr7–*„€¬5åME0ð½‘ø(€€€€€€€€€€€€€€ñ‘Ðù9¥¹àƒ¢3¢ÒŒð½‘Ðø(€€€€€€€€€€€€€€ñ‘ûš&cžº‡–&7ž®¼‘¥ÍÓ¾ò3–æÛ–>7–BG’îžB€½…Á¤ƒ–"Ã–B;ž®¼ð½‘ø(€€€€€€€€€€€€ð½‘°ø(€€€€€€€€€€ð½Í•Ñ¥½¸ø(€€€€€€€€ð½‘¥Øø(€€€€€€ð½Í•Ñ¥½¸ø(€€€€ð½µ…¥¸ø((€€€€ñ‘¥Ø(€€€€€Øµ¥˜ô‰Í•±•Ñ•‘½Õµ•¹Ðˆ(€€€€€±…ÍÌô‰‘½Õµ•¹Ðµ‘¥…±½œµ‰…­‘É½Àˆ(€€€€€É½±”ô‰ÁÉ•Í•¹Ñ…Ñ¥½¸ˆ(€€€€€±¥¬¹Í•±˜ô‰±½Í•½Õµ•¹Ñ•Ñ…¥±Ìˆ(€€€€ø(€€€€€€ñÍ•Ñ¥½¸(€€€€€€€±…ÍÌô‰‘½Õµ•¹Ðµ‘¥…±½œˆ(€€€€€€€É½±”ô‰‘¥…±½œˆ(€€€€€€€…É¥„µµ½‘…°ô‰ÑÉÕ”ˆ(€€€€€€€€é…É¥„µ±…‰•°ô‰€‘íÍ•±•Ñ•‘½Õµ•¹Ð¹™¥±•9…µ•ôƒšZš†¢¾›š€ˆ(€€€€€€ø(€€€€€€€€ñ¡•…‘•È±…ÍÌô‰‘½Õµ•¹Ðµ‘¥…±½œµ¡•…‘•Èˆø(€€€€€€€€€€ñ‘¥Øø(€€€€€€€€€€€€ñÀ±…ÍÌô‰•å•‰É½Üˆù¡Õ¹¬•Ñ…¥±Ìð½Àø(€€€€€€€€€€€€ñ ÈùíìÍ•±•Ñ•‘½Õµ•¹Ð¹™¥±•9…µ”õôð½ Èø(€€€€€€€€€€€€ñÍÁ…¸ø(€€€€€€€€€€€€€íìÍ•±•Ñ•‘½Õµ•¹Ð¹¡…É½Õ¹Ðõôƒ–¶_ž²˜ƒ
ÜíìÍ•±•Ñ•‘½Õµ•¹Ð¹¡Õ¹­½Õ¹Ðõô¡Õ¹­Ìƒ
ÜíìÍ•±•Ñ•‘½Õµ•¹Ð¹ÕÁ‘…Ñ•‘Ðõô(€€€€€€€€€€€€ð½ÍÁ…¸ø(€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€ñ‰ÕÑÑ½¸ÑåÁ”ô‰‰ÕÑÑ½¸ˆ…É¥„µ±…‰•°ô‹–Ï¦^·šZš†¢¾›šˆ±¥¬ô‰±½Í•½Õµ•¹Ñ•Ñ…¥±Ìˆû\ð½‰ÕÑÑ½¸ø(€€€€€€€€ð½¡•…‘•Èø((€€€€€€€€ñ‘¥Ø±…ÍÌô‰‘½Õµ•¹Ðµ‘¥…±½œµÍÕµµ…Éäˆø(€€€€€€€€€€ñÍÁ…¸û–"–"¢ž–"dð½ÍÁ…¸ø(€€€€€€€€€€ñÍÑÉ½¹œûš¾?šº×šr–’h€ÔÀÀƒ–¶_ž²›¾ò3žnã¦
ïž&šº×’þwžVd€àÀƒ–¶_ž²›¦7–>€ð½ÍÑÉ½¹œø(€€€€€€€€€€ñÀùíìÍ•±•Ñ•‘½Õµ•¹Ð¹ÁÉ•Ù¥•Üõôð½Àø(€€€€€€€€ð½‘¥Øø((€€€€€€€€ñ‘¥Ø±…ÍÌô‰¡Õ¹¬µ±¥ÍÐˆø(€€€€€€€€€€ñ‘¥ØØµ¥˜ô‰¥Í1½…‘¥¹½Õµ•¹Ñ•Ñ…¥±Ìˆ±…ÍÌô‰‘½Õµ•¹Ðµ•µÁÑäˆûš¶–r£¢¾ï–>[šZš†–"–"žîOšzp¸¸¸ð½‘¥Øø(€€€€€€€€€€ñ‘¥ØØµ•±Í”µ¥˜ô‰‘½Õµ•¹Ñ•Ñ…¥±ÍÉÉ½Èˆ±…ÍÌô‰‘½Õµ•¹Ðµ•ÉÉ½Èˆùíì‘½Õµ•¹Ñ•Ñ…¥±ÍÉÉ½Èõôð½‘¥Øø(€€€€€€€€€€ñ‘¥ØØµ•±Í”µ¥˜ôˆ…Í•±•Ñ•‘½Õµ•¹Ñ¡Õ¹­Ì¹±•¹Ñ ˆ±…ÍÌô‰‘½Õµ•¹Ðµ•µÁÑäˆû¢¾—šZš†šjš^ƒ–"–"žîOšzsŽð½‘¥Øø(€€€€€€€€€€ñ…ÉÑ¥±”Øµ™½Èô‰¡Õ¹¬¥¸Í•±•Ñ•‘½Õµ•¹Ñ¡Õ¹­ÌˆØµ•±Í”€é­•äô‰¡Õ¹¬¹¥ˆ±…ÍÌô‰¡Õ¹¬µ…Éˆø(€€€€€€€€€€€€ñ‘¥Ø±…ÍÌô‰¡Õ¹¬µ…Éµ¡•…‘•Èˆø(€€€€€€€€€€€€€€ñÍÑÉ½¹œù¡Õ¹¬íì¡Õ¹¬¹¥¹‘•àõôð½ÍÑÉ½¹œø(€€€€€€€€€€€€€€ñÍÁ…¸ùíì¡Õ¹¬¹¡…É½Õ¹Ðõôƒ–¶_ž²˜ƒ
Üƒ’ö7žö¸íì¡Õ¹¬¹ÍÑ…ÉÑ=™™Í•Ðõôµíì¡Õ¹¬¹•¹‘=™™Í•Ðõôð½ÍÁ…¸ø(€€€€€€€€€€€€ð½‘¥Øø(€€€€€€€€€€€€ñÀùíì¡Õ¹¬¹½¹Ñ•¹Ðõôð½Àø(€€€€€€€€€€ð½…ÉÑ¥±”ø(€€€€€€€€ð½‘¥Øø(€€€€€€ð½Í•Ñ¥½¸ø(€€€€ð½‘¥Øø(€€ð½‘¥Øø(ð½Ñ•µÁ±…Ñ”ø(