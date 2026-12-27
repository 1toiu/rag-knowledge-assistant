export const apiBaseUrl = import.meta.env.DEV ? "" : "http://127.0.0.1:8080";
export const TOKEN_STORAGE_KEY = "rag_auth_token";
export const USER_STORAGE_KEY = "rag_auth_user";

export function formatTime(value) {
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

export function normalizeDocument(document) {
  return {
    ...document,
    type: document.extension?.toUpperCase() || "DOC",
    updatedAt: formatTime(document.uploadedAt),
  };
}

export function normalizeEntry(entry) {
  return {
    ...entry,
    createdAtLabel: formatTime(entry.createdAt),
    updatedAtLabel: formatTime(entry.updatedAt),
  };
}

export function createApiClient({ getToken, onUnauthorized }) {
  return async function apiFetch(path, options = {}) {
    const token = getToken();
    const headers = new Headers(options.headers || {});
    if (token) {
      headers.set("Authorization", `Bearer ${token}`);
    }

    let response;
    try {
      response = await fetch(`${apiBaseUrl}${path}`, {
        ...options,
        headers,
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

    if (response.status === 401 && token) {
      const msg = result?.message || "登录状态已失效，请重新登录。";
      onUnauthorized?.(msg);
      throw new Error(msg);
    }

    if (!response.ok || result?.success === false) {
      if (!result && response.status >= 500) {
        throw new Error("后端服务未启动或暂时无法连接，请确认 8080 端口后端已启动。");
      }
      throw new Error(result?.message || `HTTP ${response.status}`);
    }

    return result;
  };
}
