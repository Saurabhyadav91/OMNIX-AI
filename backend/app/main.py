from __future__ import annotations

from typing import Optional

from fastapi import FastAPI, Header, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field

from .config import BackendSettings
from .database import OmnixDatabaseStore
from .service import OmnixBackendService, ServiceHttpError

settings = BackendSettings.from_env()
store = OmnixDatabaseStore(settings.db_path)
service = OmnixBackendService(settings=settings, store=store)

app = FastAPI(
    title="OMNIX Companion Backend",
    version="1.0.0",
    description="Authenticated AI proxy, personal memory API, and entitlement service for OMNIX.",
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=list(settings.cors_origins),
    allow_credentials=True,
    allow_methods=["GET", "POST", "PUT", "DELETE"],
    allow_headers=["Authorization", "Content-Type"],
)


class ChatRequest(BaseModel):
    prompt: str = Field(..., min_length=1, max_length=6000)
    language: str = Field(default="en", pattern="^(en|hi)$")
    include_memories: bool = True


class MemoryUpsertRequest(BaseModel):
    id: Optional[str] = Field(default=None, max_length=128)
    category: str = Field(default="CONTEXT", pattern="^(PREFERENCE|PERSONAL|INSTRUCTION|CONTEXT)$")
    title: str = Field(..., min_length=1, max_length=120)
    content: str = Field(default="", max_length=2000)
    pinned: bool = False
    sensitive: bool = False


def _run_service(fn):
    try:
        return fn()
    except ServiceHttpError as exc:
        raise HTTPException(status_code=exc.status_code, detail=exc.detail) from exc


@app.get("/health")
def health():
    return service.health()


@app.get("/v1/entitlements")
def get_entitlements(authorization: Optional[str] = Header(default=None)):
    return _run_service(lambda: service.get_entitlements(authorization))


@app.get("/v1/memories")
def list_memories(authorization: Optional[str] = Header(default=None)):
    return _run_service(lambda: service.list_memories(authorization))


@app.post("/v1/memories")
def upsert_memory(
    body: MemoryUpsertRequest,
    authorization: Optional[str] = Header(default=None),
):
    return _run_service(
        lambda: service.upsert_memory(
            auth_header=authorization,
            category=body.category,
            title=body.title,
            content=body.content,
            pinned=body.pinned,
            sensitive=body.sensitive,
            memory_id=body.id,
        )
    )


@app.delete("/v1/memories/{memory_id}")
def delete_memory(memory_id: str, authorization: Optional[str] = Header(default=None)):
    return _run_service(lambda: service.delete_memory(authorization, memory_id))


@app.post("/v1/chat")
def chat(body: ChatRequest, authorization: Optional[str] = Header(default=None)):
    return _run_service(
        lambda: service.chat(
            auth_header=authorization,
            prompt=body.prompt,
            language=body.language,
            include_memories=body.include_memories,
        )
    )
