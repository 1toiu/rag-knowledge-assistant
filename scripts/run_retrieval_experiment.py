from __future__ import annotations

import json
import os
import statistics
import subprocess
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parent.parent
CORPUS_DIR = ROOT / "docs" / "experiments" / "corpus"
QUESTIONS_PATH = ROOT / "docs" / "experiments" / "test-questions.json"
RESULTS_JSON_PATH = ROOT / "docs" / "experiments" / "experiment-results.json"
JAR_PATH = ROOT / "backend" / "target" / "rag-knowledge-backend-0.1.0-SNAPSHOT.jar"

BACKEND_PORT = 18080
EMBEDDING_PORT = 18001
BACKEND_URL = f"http://127.0.0.1:{BACKEND_PORT}"
EMBEDDING_URL = f"http://127.0.0.1:{EMBEDDING_PORT}"


def http_json(
    url: str,
    method: str = "GET",
    payload: dict[str, Any] | None = None,
    token: str | None = None,
    timeout: float = 15.0,
) -> tuple[int, dict[str, Any], float]:
    headers: dict[str, str] = {}
    data: bytes | None = None
    if payload is not None:
        data = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        headers["Content-Type"] = "application/json; charset=utf-8"
        headers["Content-Length"] = str(len(data))
    if token:
        headers["Authorization"] = f"Bearer {token}"

    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    start = time.perf_counter()
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            raw = resp.read().decode("utf-8")
            elapsed_ms = (time.perf_counter() - start) * 1000.0
            return resp.status, json.loads(raw), elapsed_ms
    except urllib.error.HTTPError as err:
        raw = err.read().decode("utf-8", errors="replace")
        elapsed_ms = (time.perf_counter() - start) * 1000.0
        try:
            body = json.loads(raw)
        except json.JSONDecodeError:
            body = {"raw": raw}
        return err.code, body, elapsed_ms


def http_multipart_upload(url: str, file_path: Path, token: str) -> tuple[int, dict[str, Any], float]:
    boundary = "----RagEvalBoundary20261227"
    file_bytes = file_path.read_bytes()
    parts = [
        f"--{boundary}\r\n".encode("utf-8"),
        f'Content-Disposition: form-data; name="file"; filename="{file_path.name}"\r\n'.encode("utf-8"),
        b"Content-Type: text/markdown; charset=utf-8\r\n\r\n",
        file_bytes,
        f"\r\n--{boundary}--\r\n".encode("utf-8"),
    ]
    body = b"".join(parts)
    headers = {
        "Content-Type": f"multipart/form-data; boundary={boundary}",
        "Content-Length": str(len(body)),
        "Authorization": f"Bearer {token}",
    }
    req = urllib.request.Request(url, data=body, headers=headers, method="POST")
    start = time.perf_counter()
    with urllib.request.urlopen(req, timeout=15.0) as resp:
        raw = resp.read().decode("utf-8")
        elapsed_ms = (time.perf_counter() - start) * 1000.0
        return resp.status, json.loads(raw), elapsed_ms


def wait_until_up(url: str, label: str, timeout_s: float = 45.0) -> None:
    deadline = time.time() + timeout_s
    while time.time() < deadline:
        try:
            status, _, _ = http_json(url, timeout=2.0)
            if status == 200:
                return
        except Exception:
            pass
        time.sleep(0.5)
    raise RuntimeError(f"{label} did not become healthy within {timeout_s}s: {url}")


def p95(values: list[float]) -> float:
    if not values:
        return 0.0
    ordered = sorted(values)
    idx = min(len(ordered) - 1, max(0, int(round(0.95 * len(ordered))) - 1))
    return round(ordered[idx], 2)


def main() -> None:
    if not JAR_PATH.exists():
        raise FileNotFoundError(f"Backend jar not found: {JAR_PATH}. Run 'mvn -DskipTests package' first.")

    emb_code = (
        f"import sys; sys.path.insert(0, {str(ROOT / 'embedding-service')!r}); "
        f"import app; app.run('127.0.0.1', {EMBEDDING_PORT})"
    )
    emb_proc = subprocess.Popen(
        [sys.executable, "-c", emb_code],
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
    )

    backend_cmd = [
        "java",
        "-jar",
        str(JAR_PATH),
        f"--server.port={BACKEND_PORT}",
        "--spring.datasource.url=jdbc:h2:mem:rag_eval;MODE=PostgreSQL;DATABASE_TO_UPPER=false;DB_CLOSE_DELAY=-1",
        "--spring.h2.console.enabled=false",
        f"--app.embedding.base-url={EMBEDDING_URL}",
        "--app.llm.api-key=",
    ]
    backend_proc = subprocess.Popen(
        backend_cmd,
        cwd=str(ROOT / "backend"),
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
    )

    try:
        wait_until_up(f"{EMBEDDING_URL}/health", "Python embedding-service")
        wait_until_up(f"{BACKEND_URL}/api/health", "Spring Boot backend")

        # 1. Authenticate admin & user
        _, admin_login, login_ms = http_json(
            f"{BACKEND_URL}/api/auth/login",
            method="POST",
            payload={"username": "admin", "password": "admin123"},
        )
        admin_token = admin_login["data"]["token"]

        _, user_login, _ = http_json(
            f"{BACKEND_URL}/api/auth/login",
            method="POST",
            payload={"username": "user", "password": "user123"},
        )
        user_token = user_login["data"]["token"]

        # 2. Functional checks (auth boundary + upload + category/tag + entry)
        unauth_status, _, _ = http_json(f"{BACKEND_URL}/api/documents")
        forbidden_status, _, _ = http_json(
            f"{BACKEND_URL}/api/categories",
            method="POST",
            payload={"name": "越权测试"},
            token=user_token,
        )

        uploaded_docs = []
        for md_file in sorted(CORPUS_DIR.glob("*.md")):
            status, body, ms = http_multipart_upload(f"{BACKEND_URL}/api/documents/upload", md_file, admin_token)
            assert status == 200 and body["success"], f"Upload failed for {md_file.name}: {body}"
            uploaded_docs.append({
                "fileName": body["data"]["fileName"],
                "charCount": body["data"]["charCount"],
                "chunkCount": body["data"]["chunkCount"],
                "uploadMs": round(ms, 2),
            })

        _, cat_resp, _ = http_json(
            f"{BACKEND_URL}/api/categories",
            method="POST",
            payload={"name": "答辩准备"},
            token=admin_token,
        )
        cat_id = cat_resp["data"]["id"]

        _, tag1_resp, _ = http_json(
            f"{BACKEND_URL}/api/tags", method="POST", payload={"name": "演示清单"}, token=admin_token
        )
        _, tag2_resp, _ = http_json(
            f"{BACKEND_URL}/api/tags", method="POST", payload={"name": "系统测试"}, token=admin_token
        )

        entry_content = (
            "毕业答辩现场演示前，需要依次核对四个本地服务端口：MySQL 数据库 3306 端口、"
            "Spring Boot 后端 8080 端口、Vue 前端 5173 端口以及 Python 向量调试服务 8001 端口。"
            "演示权限对比时，推荐使用内置管理员账号 admin 与普通用户账号 user，分别展示文档上传删除、"
            "知识条目维护、用户角色切换以及两个账号之间问答历史的独立隔离效果。"
        )
        _, entry_resp, entry_create_ms = http_json(
            f"{BACKEND_URL}/api/knowledge-entries",
            method="POST",
            payload={
                "title": "毕业答辩现场演示检查清单",
                "content": entry_content,
                "categoryId": cat_id,
                "tagIds": [tag1_resp["data"]["id"], tag2_resp["data"]["id"]],
            },
            token=admin_token,
        )
        entry_info = {
            "id": entry_resp["data"]["id"],
            "title": entry_resp["data"]["title"],
            "chunkCount": entry_resp["data"]["chunkCount"],
            "createMs": round(entry_create_ms, 2),
        }

        # Warm up 1 call each to avoid cold JIT skew
        http_json(
            f"{BACKEND_URL}/api/retrieval/debug",
            method="POST",
            payload={"question": "文档切分 overlap", "topK": 3},
            token=user_token,
        )
        http_json(
            f"{BACKEND_URL}/api/retrieval/vector-debug",
            method="POST",
            payload={"question": "文档切分 overlap", "topK": 3},
            token=user_token,
        )

        # 3. Run retrieval comparison benchmark across all 15 questions (3 measured rounds each)
        questions = json.loads(QUESTIONS_PATH.read_text(encoding="utf-8"))
        rounds = 3
        question_results = []
        all_kw_ms: list[float] = []
        all_vec_ms: list[float] = []

        for q in questions:
            kw_times = []
            vec_times = []
            kw_last: dict[str, Any] = {}
            vec_last: dict[str, Any] = {}

            for _ in range(rounds):
                s1, b1, t1 = http_json(
                    f"{BACKEND_URL}/api/retrieval/debug",
                    method="POST",
                    payload={"question": q["question"], "topK": 3},
                    token=user_token,
                )
                assert s1 == 200 and b1["success"]
                kw_times.append(t1)
                kw_last = b1["data"]

                s2, b2, t2 = http_json(
                    f"{BACKEND_URL}/api/retrieval/vector-debug",
                    method="POST",
                    payload={"question": q["question"], "topK": 3},
                    token=user_token,
                )
                assert s2 == 200 and b2["success"]
                vec_times.append(t2)
                vec_last = b2["data"]

            all_kw_ms.extend(kw_times)
            all_vec_ms.extend(vec_times)

            kw_matches = kw_last.get("matches", [])
            vec_matches = vec_last.get("matches", [])
            expected = q["expectedSource"]

            kw_top3 = [m["fileName"] for m in kw_matches]
            vec_top3 = [m["fileName"] for m in vec_matches]

            if expected is None:
                # Out-of-domain question: success means 0 matches (no false positive)
                kw_hit1 = len(kw_top3) == 0
                kw_hit3 = len(kw_top3) == 0
                vec_hit1 = len(vec_top3) == 0
                vec_hit3 = len(vec_top3) == 0
            else:
                kw_hit1 = len(kw_top3) > 0 and kw_top3[0] == expected
                kw_hit3 = expected in kw_top3
                vec_hit1 = len(vec_top3) > 0 and vec_top3[0] == expected
                vec_hit3 = expected in vec_top3

            question_results.append({
                "id": q["id"],
                "category": q["category"],
                "question": q["question"],
                "expectedSource": expected,
                "keyword": {
                    "matchedCount": kw_last.get("matchedCount", 0),
                    "top1Source": kw_top3[0] if kw_top3 else None,
                    "top1Score": kw_matches[0]["score"] if kw_matches else 0,
                    "top3Sources": kw_top3,
                    "hitAt1": kw_hit1,
                    "hitAt3": kw_hit3,
                    "avgMs": round(statistics.mean(kw_times), 2),
                },
                "vector": {
                    "matchedCount": vec_last.get("matchedCount", 0),
                    "scannedChunkCount": vec_last.get("scannedChunkCount", 0),
                    "dimension": vec_last.get("dimension", 0),
                    "top1Source": vec_top3[0] if vec_top3 else None,
                    "top1Score": vec_matches[0]["score"] if vec_matches else 0.0,
                    "top3Sources": vec_top3,
                    "hitAt1": vec_hit1,
                    "hitAt3": vec_hit3,
                    "avgMs": round(statistics.mean(vec_times), 2),
                },
            })

        # 4. API endpoint latency baseline (5 runs each)
        endpoint_latencies: dict[str, list[float]] = {
            "GET /api/health": [],
            "GET /api/documents": [],
            "GET /api/knowledge-entries": [],
            "POST /api/chat (mock)": [],
            "GET /api/chat/history": [],
        }
        for _ in range(5):
            _, _, t = http_json(f"{BACKEND_URL}/api/health")
            endpoint_latencies["GET /api/health"].append(t)
            _, _, t = http_json(f"{BACKEND_URL}/api/documents", token=user_token)
            endpoint_latencies["GET /api/documents"].append(t)
            _, _, t = http_json(f"{BACKEND_URL}/api/knowledge-entries", token=user_token)
            endpoint_latencies["GET /api/knowledge-entries"].append(t)
            _, _, t = http_json(
                f"{BACKEND_URL}/api/chat",
                method="POST",
                payload={
                    "question": "文档切分时每个 chunk 最多包含多少字符？",
                    "model": "deepseek-v4-flash",
                    "temperature": 0.3,
                    "maxTokens": 512,
                },
                token=user_token,
            )
            endpoint_latencies["POST /api/chat (mock)"].append(t)
            _, _, t = http_json(f"{BACKEND_URL}/api/chat/history", token=user_token)
            endpoint_latencies["GET /api/chat/history"].append(t)

        # Compute summary metrics
        in_domain = [r for r in question_results if r["expectedSource"] is not None]
        out_domain = [r for r in question_results if r["expectedSource"] is None]

        def group_stats(items: list[dict[str, Any]], key: str) -> dict[str, Any]:
            n = len(items)
            h1 = sum(1 for r in items if r[key]["hitAt1"])
            h3 = sum(1 for r in items if r[key]["hitAt3"])
            return {
                "count": n,
                "hitAt1Count": h1,
                "hitAt1Rate": round(h1 / n * 100, 1) if n else 0.0,
                "hitAt3Count": h3,
                "hitAt3Rate": round(h3 / n * 100, 1) if n else 0.0,
            }

        categories_order = sorted({r["category"] for r in question_results})
        by_category = {}
        for cat in categories_order:
            subset = [r for r in question_results if r["category"] == cat]
            by_category[cat] = {
                "keyword": group_stats(subset, "keyword"),
                "vector": group_stats(subset, "vector"),
            }

        report = {
            "executedAt": datetime.now().isoformat(timespec="seconds"),
            "environment": {
                "backendUrl": BACKEND_URL,
                "embeddingUrl": EMBEDDING_URL,
                "database": "H2 in-memory (isolated evaluation instance)",
                "topK": 3,
                "roundsPerQuestion": rounds,
                "totalChunksIndexed": sum(d["chunkCount"] for d in uploaded_docs) + entry_info["chunkCount"],
            },
            "functionalChecks": {
                "unauthenticatedStatus": unauth_status,
                "normalUserAdminWriteStatus": forbidden_status,
                "loginLatencyMs": round(login_ms, 2),
                "uploadedDocuments": uploaded_docs,
                "syncedKnowledgeEntry": entry_info,
            },
            "summary": {
                "inDomainTotal": len(in_domain),
                "outDomainTotal": len(out_domain),
                "inDomainKeyword": group_stats(in_domain, "keyword"),
                "inDomainVector": group_stats(in_domain, "vector"),
                "outDomainKeywordZeroFalsePositive": sum(1 for r in out_domain if r["keyword"]["matchedCount"] == 0),
                "outDomainVectorZeroFalsePositive": sum(1 for r in out_domain if r["vector"]["matchedCount"] == 0),
                "byCategory": by_category,
                "keywordLatencyMs": {
                    "avg": round(statistics.mean(all_kw_ms), 2),
                    "min": round(min(all_kw_ms), 2),
                    "max": round(max(all_kw_ms), 2),
                    "p95": p95(all_kw_ms),
                },
                "vectorLatencyMs": {
                    "avg": round(statistics.mean(all_vec_ms), 2),
                    "min": round(min(all_vec_ms), 2),
                    "max": round(max(all_vec_ms), 2),
                    "p95": p95(all_vec_ms),
                },
            },
            "endpointLatencySummaryMs": {
                ep: {
                    "avg": round(statistics.mean(vals), 2),
                    "min": round(min(vals), 2),
                    "max": round(max(vals), 2),
                    "p95": p95(vals),
                }
                for ep, vals in endpoint_latencies.items()
            },
            "questions": question_results,
        }

        RESULTS_JSON_PATH.write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")
        print(json.dumps(report["summary"], ensure_ascii=False, indent=2))
    finally:
        for proc in (backend_proc, emb_proc):
            try:
                proc.terminate()
                proc.wait(timeout=8)
            except Exception:
                proc.kill()


if __name__ == "__main__":
    main()
