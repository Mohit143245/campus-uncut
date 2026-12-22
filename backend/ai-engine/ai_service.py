"""
Yumiko — UniLens Friendly Local AI & AISHE PDF RAG Service
Listens on http://127.0.0.1:8001
Powered locally by llama-server (Qwen3-4B GGUF) on http://127.0.0.1:8081
Supports real-time token streaming (SSE) + instant conversational replies + AISHE PDF RAG
"""

import json
import math
import os
import re
import uuid
from collections import Counter
from pathlib import Path
from typing import Dict, Generator, List, Optional, Tuple

import requests
from flask import Flask, Response, jsonify, request, stream_with_context
from pypdf import PdfReader

BASE_DIR = Path(__file__).resolve().parent
PDF_DIR = BASE_DIR / "pdfs"
KNOWLEDGE_DIR = BASE_DIR / "knowledge"
INDEX_PATH = KNOWLEDGE_DIR / "index.json"

LLAMA_URL = os.environ.get("LLAMA_URL", "http://127.0.0.1:8081").rstrip("/")
ASSISTANT_NAME = "Yumiko"

PDF_DIR.mkdir(parents=True, exist_ok=True)
KNOWLEDGE_DIR.mkdir(parents=True, exist_ok=True)

STOP_WORDS = {
    "the", "and", "for", "with", "that", "this", "from", "have", "what", "which",
    "where", "when", "who", "whom", "your", "their", "about", "into", "over",
    "under", "between", "after", "before", "does", "did", "will", "would",
    "could", "should", "also", "more", "most", "some", "such", "only", "very",
    "than", "then", "them", "they", "been", "being", "were", "was", "are", "is",
    "can", "you", "me", "my", "our", "please", "tell", "give", "show", "find",
    "explain", "list", "info", "information", "details", "according", "pdf",
    "report", "document", "page", "yumiko"
}

app = Flask(__name__)
app.config["MAX_CONTENT_LENGTH"] = 50 * 1024 * 1024


def tokenize(text: str) -> List[str]:
    tokens = re.findall(r"[a-z0-9]{2,}", (text or "").lower())
    return [t for t in tokens if t not in STOP_WORDS]


def load_index() -> Dict:
    if INDEX_PATH.exists():
        try:
            with INDEX_PATH.open("r", encoding="utf-8") as f:
                data = json.load(f)
                if isinstance(data, dict) and "documents" in data and "chunks" in data:
                    return data
        except Exception:
            pass
    return {"documents": [], "chunks": []}


def save_index(index: Dict) -> None:
    tmp = INDEX_PATH.with_suffix(".tmp")
    with tmp.open("w", encoding="utf-8") as f:
        json.dump(index, f, ensure_ascii=False, indent=2)
    tmp.replace(INDEX_PATH)


def chunk_text(text: str, size: int = 850, overlap: int = 140) -> List[str]:
    cleaned = re.sub(r"[ \t]+", " ", text or "").strip()
    cleaned = re.sub(r"\n{3,}", "\n\n", cleaned)
    if not cleaned:
        return []
    if len(cleaned) <= size:
        return [cleaned]
    chunks = []
    start = 0
    while start < len(cleaned):
        end = min(len(cleaned), start + size)
        if end < len(cleaned):
            ws = cleaned.rfind(" ", start + int(size * 0.65), end)
            if ws != -1:
                end = ws
        piece = cleaned[start:end].strip()
        if piece:
            chunks.append(piece)
        if end >= len(cleaned):
            break
        start = max(start + 1, end - overlap)
    return chunks


def index_pdf_file(pdf_path: Path, display_name: Optional[str] = None) -> Dict:
    reader = PdfReader(str(pdf_path))
    doc_id = uuid.uuid4().hex[:12]
    filename = display_name or pdf_path.name
    pages_count = len(reader.pages)
    new_chunks = []

    for page_idx, page in enumerate(reader.pages, start=1):
        try:
            raw = page.extract_text() or ""
        except Exception:
            raw = ""
        for piece in chunk_text(raw):
            new_chunks.append({
                "id": f"{doc_id}-{page_idx}-{len(new_chunks)}",
                "docId": doc_id,
                "filename": filename,
                "page": page_idx,
                "text": piece
            })

    doc_meta = {
        "docId": doc_id,
        "filename": filename,
        "storedName": pdf_path.name,
        "pages": pages_count,
        "chunks": len(new_chunks),
        "sizeBytes": pdf_path.stat().st_size
    }

    idx = load_index()
    idx["documents"].append(doc_meta)
    idx["chunks"].extend(new_chunks)
    save_index(idx)
    return doc_meta


def auto_index_existing_pdfs() -> None:
    idx = load_index()
    known = {d.get("storedName") for d in idx.get("documents", [])}
    for pdf in sorted(PDF_DIR.glob("*.pdf")):
        if pdf.name not in known:
            try:
                index_pdf_file(pdf, pdf.name)
                print(f"[Yumiko] Auto-indexed PDF: {pdf.name}")
            except Exception as exc:
                print(f"[Yumiko] Failed to index {pdf.name}: {exc}")


def retrieve_pdf_chunks(query: str, top_k: int = 3) -> List[Tuple[Dict, float]]:
    idx = load_index()
    chunks = idx.get("chunks", [])
    if not chunks:
        return []

    q_tokens = tokenize(query)
    if not q_tokens:
        return [(c, 1.0) for c in chunks[: min(top_k, 2)]]

    q_set = Counter(q_tokens)
    doc_freq = Counter()
    tokenized_chunks = []
    for c in chunks:
        ct = tokenize(c.get("text", ""))
        tokenized_chunks.append(ct)
        for t in set(ct):
            if t in q_set:
                doc_freq[t] += 1

    n_docs = len(chunks)
    avg_len = max(1.0, sum(len(ct) for ct in tokenized_chunks) / n_docs)
    k1, b = 1.5, 0.75

    scored = []
    for chunk, ct in zip(chunks, tokenized_chunks):
        if not ct:
            continue
        tf = Counter(ct)
        dl = len(ct)
        score = 0.0
        for term, qf in q_set.items():
            if tf[term] == 0:
                continue
            df = doc_freq[term]
            idf = math.log(1.0 + (n_docs - df + 0.5) / (df + 0.5))
            denom = tf[term] + k1 * (1.0 - b + b * dl / avg_len)
            score += idf * ((tf[term] * (k1 + 1.0)) / denom) * (1.0 + 0.1 * min(qf, 3))
        if score > 0:
            scored.append((chunk, round(score, 3)))

    scored.sort(key=lambda pair: pair[1], reverse=True)
    return scored[:top_k]


def check_llm_health() -> Tuple[bool, str]:
    try:
        r = requests.get(f"{LLAMA_URL}/health", timeout=2.5)
        if r.status_code == 200:
            data = r.json() if r.headers.get("content-type", "").startswith("application/json") else {}
            status = data.get("status", "ok")
            return (status == "ok", status)
        return (False, f"HTTP {r.status_code}")
    except Exception:
        return (False, "offline")


def strip_think_tags(text: str) -> str:
    return re.sub(r"<think>.*?</think>", "", text or "", flags=re.DOTALL | re.IGNORECASE).strip()


def instant_friendly_reply(question: str) -> Optional[str]:
    """Sub-50ms warm replies for casual greetings."""
    q = re.sub(r"[!?.,]+", "", (question or "").strip().lower())
    if re.match(r"^(hi+|hey+|hello+|heyy+|yo+|sup+|namaste|good (morning|afternoon|evening))(\s+yumiko)?$", q):
        return (
            "Hey! I'm Yumiko, your UniLens college buddy. Just finished 12th and figuring out where to study? "
            "Tell me your city, course (like B.Tech, BCA, or Nursing), or budget and I'll help you shortlist real colleges!"
        )
    if re.search(r"(who are you|what is your name|what'?s your name|introduce yourself)", q):
        return (
            "I'm Yumiko — your friendly UniLens guide for finding the right college after 12th! "
            "I pull real verified colleges from our database and can read any brochure or PDF you share."
        )
    if re.search(r"(how are you|how'?s it going|what'?s up)", q):
        return (
            "Doing great and ready to help you explore colleges! "
            "Which city or course are you thinking about?"
        )
    if re.match(r"^(thanks|thank you|thx|ty)(\s+yumiko)?$", q):
        return "Anytime! Ask me whenever you want to compare campuses or explore another city."
    if re.match(r"^(bye+|goodbye|see ya|later)(\s+yumiko)?$", q):
        return "See you around! Best of luck with your college journey."
    return None


def build_yumiko_messages(
    question: str,
    candidates: List[Dict],
    citations: List[Tuple[Dict, float]],
    mode: str,
    budget_text: Optional[str] = None,
    history: Optional[List[Dict]] = None,
) -> List[Dict]:
    college_lines = []
    for i, c in enumerate(candidates[:4], start=1):
        loc = ", ".join(p for p in [c.get("district"), c.get("state")] if p) or "India"
        mgmt = c.get("management") or ("University — check official site for type" if c.get("nodeType") == "University" else "Check official site")
        college_lines.append(f"{i}. {c.get('name', 'Unknown')} ({c.get('aisheCode', '')}) | {loc} | {mgmt}")

    pdf_limit = 2 if mode == "hybrid" else 3
    pdf_chars = 360 if mode == "hybrid" else 480
    pdf_lines = []
    for chunk, _ in citations[:pdf_limit]:
        excerpt = chunk["text"][:pdf_chars].replace("\n", " ")
        pdf_lines.append(f"[{chunk['filename']}, p.{chunk['page']}] {excerpt}")

    rules = [
        "Only mention colleges listed in VERIFIED MATCHES. Do not invent names, fees, or rankings.",
        "Copy each college's Government/Private status strictly as listed; never guess it.",
        "Never claim a college is within budget — remind students to verify current fees on official sites.",
        "Keep it warm, friendly, and brief (3-4 sentences)."
    ]
    if pdf_lines:
        rules.append("Cite facts from PDF excerpts using the exact filename and page shown.")
    else:
        rules.append("No PDF is attached, so never write page citations or brackets.")

    system_prompt = (
        "You are Yumiko, a warm, friendly AI college buddy in UniLens for Indian students.\n"
        + "\n".join(f"- {r}" for r in rules)
    )

    messages: List[Dict] = [{"role": "system", "content": system_prompt}]

    # Include last 2 conversation turns for natural follow-ups without bloating CPU prompt time
    if history:
        for h in history[-4:]:
            role = h.get("role")
            content = str(h.get("content", "")).strip()
            if role in ("user", "assistant") and content:
                messages.append({"role": role, "content": content[:260]})

    ctx = []
    if budget_text:
        ctx.append(f"USER BUDGET: {budget_text} (NOTE: AISHE database does NOT store tuition fees.)")
    if college_lines and mode != "pdf":
        ctx.append("VERIFIED MATCHES (from Neo4j):\n" + "\n".join(college_lines))
    if pdf_lines:
        ctx.append("AISHE PDF EXCERPTS:\n" + "\n".join(pdf_lines))

    user_msg = f"Student: {question}"
    if ctx:
        user_msg += "\n\n" + "\n\n".join(ctx)
    user_msg += "\n\nReply warmly as Yumiko. /no_think"

    messages.append({"role": "user", "content": user_msg})
    return messages


def serialize_citations(citations_raw: List[Tuple[Dict, float]]) -> List[Dict]:
    return [
        {
            "docId": c["docId"],
            "filename": c["filename"],
            "page": c["page"],
            "snippet": c["text"][:220].replace("\n", " ") + ("..." if len(c["text"]) > 220 else ""),
            "score": score
        }
        for c, score in citations_raw
    ]


@app.route("/health", methods=["GET"])
def health():
    idx = load_index()
    llm_ok, llm_status = check_llm_health()
    return jsonify({
        "aiServiceOnline": True,
        "llmOnline": llm_ok,
        "llmStatus": llm_status,
        "name": ASSISTANT_NAME,
        "llamaUrl": LLAMA_URL,
        "documentsCount": len(idx.get("documents", [])),
        "chunksCount": len(idx.get("chunks", []))
    })


@app.route("/documents", methods=["GET"])
def list_documents():
    return jsonify({"documents": load_index().get("documents", [])})


@app.route("/upload-pdf", methods=["POST"])
def upload_pdf():
    if "file" not in request.files:
        return jsonify({"error": "No PDF file field provided."}), 400
    f = request.files["file"]
    if not f or not f.filename:
        return jsonify({"error": "Empty filename."}), 400
    if not f.filename.lower().endswith(".pdf"):
        return jsonify({"error": "Only .pdf files are supported."}), 400

    safe_stem = re.sub(r"[^A-Za-z0-9._-]", "_", Path(f.filename).stem)[:60] or "aishe"
    stored_name = f"{uuid.uuid4().hex[:8]}_{safe_stem}.pdf"
    dest = PDF_DIR / stored_name
    f.save(str(dest))

    try:
        doc_meta = index_pdf_file(dest, f.filename)
        if doc_meta["chunks"] == 0:
            return jsonify({
                "document": doc_meta,
                "warning": "PDF saved, but no selectable text was found (it may be scanned images)."
            }), 200
        return jsonify({"document": doc_meta}), 201
    except Exception as exc:
        if dest.exists():
            dest.unlink(missing_ok=True)
        return jsonify({"error": f"Failed to parse PDF: {exc}"}), 400


@app.route("/documents/<doc_id>", methods=["DELETE"])
def delete_document(doc_id: str):
    idx = load_index()
    target = next((d for d in idx.get("documents", []) if d.get("docId") == doc_id), None)
    if not target:
        return jsonify({"error": "Document not found."}), 404

    idx["documents"] = [d for d in idx["documents"] if d.get("docId") != doc_id]
    idx["chunks"] = [c for c in idx["chunks"] if c.get("docId") != doc_id]
    save_index(idx)

    stored_path = PDF_DIR / target.get("storedName", "")
    if stored_path.is_file():
        stored_path.unlink(missing_ok=True)

    return jsonify({"deleted": doc_id})


@app.route("/retrieve-pdf", methods=["POST"])
def retrieve_pdf_endpoint():
    body = request.get_json(silent=True) or {}
    question = str(body.get("question", "")).strip()
    citations_raw = retrieve_pdf_chunks(question, top_k=3) if len(question) >= 2 else []
    return jsonify({"pdfCitations": serialize_citations(citations_raw)})


@app.route("/chat-stream", methods=["POST"])
def chat_stream():
    body = request.get_json(silent=True) or {}
    question = str(body.get("question", "")).strip()
    mode = str(body.get("mode", "hybrid")).strip().lower()
    budget_text = body.get("budgetText")
    candidates = body.get("candidates") or []
    history = body.get("history") or []

    def event(payload: Dict) -> str:
        return f"data: {json.dumps(payload, ensure_ascii=False)}\n\n"

    def generate() -> Generator[str, None, None]:
        # 1. Instant cute fast-path for greetings / identity / training questions
        quick = instant_friendly_reply(question)
        if quick:
            yield event({"delta": quick, "done": True, "fast": True})
            return

        citations_raw = retrieve_pdf_chunks(question, top_k=3) if mode in ("pdf", "hybrid") else []

        # 2. Honest fast reply if nothing matched at all in PDF mode
        if mode == "pdf" and not citations_raw:
            yield event({
                "delta": (
                    "I don't see a brochure or PDF uploaded yet! Tap **+ PDF** at the top "
                    "to share one, and I'll read through it and answer your questions."
                ),
                "done": True,
                "fast": True
            })
            return

        llm_ok, _ = check_llm_health()
        if not llm_ok:
            fallback = (
                "I'm still waking up in the background, so I can't write a full reply right this second — "
                "but I already pulled the verified matches above from Neo4j for you!"
            )
            yield event({"delta": fallback, "done": True, "llmUsed": False})
            return

        messages = build_yumiko_messages(question, candidates, citations_raw, mode, budget_text, history)
        payload = {
            "model": "qwen3-4b",
            "messages": messages,
            "temperature": 0.45,
            "top_p": 0.9,
            "max_tokens": 140,
            "chat_template_kwargs": {"enable_thinking": False},
            "stream": True
        }

        try:
            with requests.post(f"{LLAMA_URL}/v1/chat/completions", json=payload, stream=True, timeout=220) as resp:
                resp.raise_for_status()
                in_think = False
                buf = ""
                for raw_line in resp.iter_lines(decode_unicode=True):
                    if not raw_line or not raw_line.startswith("data:"):
                        continue
                    chunk_str = raw_line[5:].strip()
                    if chunk_str == "[DONE]":
                        break
                    try:
                        chunk_json = json.loads(chunk_str)
                        delta = chunk_json["choices"][0].get("delta", {}).get("content") or ""
                    except Exception:
                        continue
                    if not delta:
                        continue

                    buf += delta
                    # Filter out any accidental <think>...</think> tokens cleanly
                    if "<think>" in buf:
                        in_think = True
                        buf = buf.split("<think>", 1)[0]
                    if in_think:
                        if "</think>" in delta:
                            in_think = False
                            buf = ""
                        continue
                    if buf:
                        yield event({"delta": buf, "done": False})
                        buf = ""
                yield event({"delta": "", "done": True, "llmUsed": True})
        except Exception:
            # Helpful grounded fallback — never show ugly stack traces to students
            if candidates:
                top_names = ", ".join(c.get("name", "") for c in candidates[:3] if c.get("name"))
                fb = f"I found solid verified options for you above — including {top_names}."
                if budget_text:
                    fb += f" Just remember AISHE doesn't list exact fees, so verify the {budget_text} budget on their official sites!"
            else:
                fb = "Sorry, I got slowed down for a moment — try asking again with a city or course name (like \"B.Tech in Chandigarh\")!"
            yield event({"delta": fb, "done": True, "llmUsed": False})

    return Response(
        stream_with_context(generate()),
        mimetype="text/event-stream",
        headers={
            "Cache-Control": "no-cache",
            "X-Accel-Buffering": "no"
        }
    )


@app.route("/ask", methods=["POST"])
def ask():
    body = request.get_json(silent=True) or {}
    question = str(body.get("question", "")).strip()
    mode = str(body.get("mode", "hybrid")).strip().lower()
    budget_text = body.get("budgetText")
    candidates = body.get("candidates") or []

    quick = instant_friendly_reply(question)
    if quick:
        return jsonify({"answer": quick, "llmUsed": True, "name": ASSISTANT_NAME, "pdfCitations": []})

    citations_raw = retrieve_pdf_chunks(question, top_k=3) if mode in ("pdf", "hybrid") else []
    citations = serialize_citations(citations_raw)

    llm_ok, _ = check_llm_health()
    if not llm_ok:
        return jsonify({
            "answer": None,
            "llmUsed": False,
            "name": ASSISTANT_NAME,
            "pdfCitations": citations,
            "warning": "Yumiko is still waking up — showing verified Neo4j matches only."
        })

    messages = build_yumiko_messages(question, candidates, citations_raw, mode, budget_text)
    payload = {
        "model": "qwen3-4b",
        "messages": messages,
        "temperature": 0.45,
        "top_p": 0.9,
        "max_tokens": 140,
        "chat_template_kwargs": {"enable_thinking": False},
        "stream": False
    }

    try:
        r = requests.post(f"{LLAMA_URL}/v1/chat/completions", json=payload, timeout=220)
        r.raise_for_status()
        answer = strip_think_tags(r.json()["choices"][0]["message"]["content"])
        return jsonify({"answer": answer, "llmUsed": True, "name": ASSISTANT_NAME, "pdfCitations": citations})
    except Exception as exc:
        return jsonify({
            "answer": None,
            "llmUsed": False,
            "name": ASSISTANT_NAME,
            "pdfCitations": citations,
            "warning": f"Yumiko ran out of time on CPU: {exc}"
        })


if __name__ == "__main__":
    auto_index_existing_pdfs()
    port = int(os.environ.get("UNILENS_AI_PORT", "8001"))
    print(f"[Yumiko] Starting on http://127.0.0.1:{port} (LLM endpoint: {LLAMA_URL})")
    app.run(host="127.0.0.1", port=port, debug=False, threaded=True)
