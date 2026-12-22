from __future__ import annotations

import json
import math
import sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from typing import Any


DIMENSION = 64


def embed_text(text: str, dimension: int = DIMENSION) -> list[float]:
    vector = [0.0] * dimension
    normalized = "".join(text.lower().split())
    if not normalized:
        return vector

    tokens = list(normalized)
    tokens.extend(normalized[index : index + 2] for index in range(max(0, len(normalized) - 1)))

    for token in tokens:
        slot = sum(ord(char) for char in token) % dimension
        vector[slot] += 1.0

    length = math.sqrt(sum(value * value for value in vector))
    if length == 0:
        return vector
    return [round(value / length, 6) for value in vector]


def embedding_response(text: str) -> dict[str, Any]:
    embedding = embed_text(text)
    return {
        "success": True,
        "textLength": len(text),
        "dimension": len(embedding),
        "embedding": embedding,
    }


class EmbeddingHandler(BaseHTTPRequestHandler):
    def do_GET(self) -> None:
        if self.path == "/health":
            self.write_json({"success": True, "status": "UP", "service": "embedding-service"})
            return
        self.write_json({"success": False, "message": "not found"}, status=404)

    def read_request_body(self) -> bytes:
        transfer_encoding = self.headers.get("Transfer-Encoding", "").lower()
        if "chunked" in transfer_encoding:
            chunks: list[bytes] = []
            while True:
                size_line = self.rfile.readline().strip()
                if not size_line:
                    break
                chunk_size = int(size_line.split(b";", 1)[0], 16)
                if chunk_size == 0:
                    self.rfile.readline()
                    break
                chunks.append(self.rfile.read(chunk_size))
                self.rfile.readline()
            return b"".join(chunks)

        content_length = int(self.headers.get("Content-Length", "0") or "0")
        return self.rfile.read(content_length) if content_length > 0 else b""

    def do_POST(self) -> None:
        if self.path != "/embed":
            self.write_json({"success": False, "message": "not found"}, status=404)
            return

        try:
            body = self.read_request_body()
            payload = json.loads(body.decode("utf-8")) if body else {}
            text = str(payload.get("text", "")).strip()
            if not text:
                self.write_json({"success": False, "message": "text is required"}, status=400)
                return
            self.write_json(embedding_response(text))
        except (json.JSONDecodeError, ValueError):
            self.write_json({"success": False, "message": "invalid json"}, status=400)

    def log_message(self, format: str, *args: Any) -> None:
        sys.stdout.write("[embedding-service] " + format % args + "\n")

    def write_json(self, payload: dict[str, Any], status: int = 200) -> None:
        data = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)


def run(host: str = "127.0.0.1", port: int = 8001) -> None:
    server = ThreadingHTTPServer((host, port), EmbeddingHandler)
    print(f"Embedding service started: http://{host}:{port}")
    server.serve_forever()


if __name__ == "__main__":
    if "--self-test" in sys.argv:
        result = embedding_response("RAG 文档检索")
        print(json.dumps({"dimension": result["dimension"], "first3": result["embedding"][:3]}, ensure_ascii=False))
    else:
        run()
