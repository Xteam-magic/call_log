from fastapi import FastAPI, HTTPException
from contextlib import asynccontextmanager
import asyncio
from fastapi.responses import FileResponse
from fastapi.staticfiles import StaticFiles
from pydantic import BaseModel
from pathlib import Path
from datetime import datetime, timezone
import sqlite3
import re

BASE = Path(__file__).resolve().parent
DB = BASE / "calls.db"
EXPORT_DIR = BASE / "exports"
WEB_DIR = BASE / "web"
EXPORT_DIR.mkdir(exist_ok=True)
WEB_DIR.mkdir(exist_ok=True)

EXPORT_INTERVAL_SECONDS = 3 * 60 * 60


async def export_loop():
    # Keep creating a 3-hour Excel snapshot while the backend is running.
    while True:
        await asyncio.sleep(EXPORT_INTERVAL_SECONDS)
        try:
            await asyncio.to_thread(write_excel)
        except Exception:
            pass


@asynccontextmanager
async def lifespan(app):
    task = asyncio.create_task(export_loop())
    try:
        yield
    finally:
        task.cancel()
        try:
            await task
        except asyncio.CancelledError:
            pass


app = FastAPI(title="salam | Call Dashboard", version="2.0", lifespan=lifespan)


def now_iso():
    return datetime.now(timezone.utc).isoformat()


def db():
    con = sqlite3.connect(DB)
    con.row_factory = sqlite3.Row
    return con


def init_db():
    con = db()
    con.executescript("""
    CREATE TABLE IF NOT EXISTS calls (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        phone_number TEXT NOT NULL,
        call_type TEXT NOT NULL,
        started_at TEXT NOT NULL,
        duration_seconds INTEGER NOT NULL DEFAULT 0,
        imported_at TEXT NOT NULL,
        UNIQUE(phone_number, call_type, started_at, duration_seconds)
    );
    CREATE TABLE IF NOT EXISTS exports (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        file_name TEXT NOT NULL,
        created_at TEXT NOT NULL,
        row_count INTEGER NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_calls_started_at ON calls(started_at DESC);
    """)
    con.commit()
    con.close()


init_db()


def normalize_phone(value: str) -> str:
    value = re.sub(r"[^0-9+]", "", value or "")
    if value.startswith("0098"):
        value = "+98" + value[4:]
    return value


class CallIn(BaseModel):
    phone_number: str
    call_type: str
    started_at: str
    duration_seconds: int = 0


class BatchIn(BaseModel):
    calls: list[CallIn]


def write_excel() -> str:
    from openpyxl import Workbook

    con = db()
    rows = con.execute(
        "SELECT phone_number, call_type, started_at, duration_seconds, imported_at "
        "FROM calls ORDER BY started_at ASC, id ASC"
    ).fetchall()
    stamp = datetime.now().strftime("%Y%m%d_%H%M%S")
    file_name = f"calls_{stamp}.xlsx"
    path = EXPORT_DIR / file_name

    wb = Workbook()
    ws = wb.active
    ws.title = "Calls"
    ws.append(["Phone Number", "Type", "Start Time", "Duration (sec)", "Imported At"])
    for row in rows:
        ws.append([
            row["phone_number"], row["call_type"], row["started_at"],
            row["duration_seconds"], row["imported_at"]
        ])
    ws.freeze_panes = "A2"
    ws.auto_filter.ref = ws.dimensions
    widths = {"A": 20, "B": 14, "C": 28, "D": 18, "E": 28}
    for col, width in widths.items():
        ws.column_dimensions[col].width = width
    wb.save(path)

    con.execute(
        "INSERT INTO exports(file_name, created_at, row_count) VALUES (?,?,?)",
        (file_name, now_iso(), len(rows)),
    )
    con.commit()
    con.close()
    return file_name


@app.get("/api/status")
def status():
    con = db()
    count = con.execute("SELECT COUNT(*) AS c FROM calls").fetchone()["c"]
    incoming = con.execute("SELECT COUNT(*) AS c FROM calls WHERE call_type='INCOMING'").fetchone()["c"]
    outgoing = con.execute("SELECT COUNT(*) AS c FROM calls WHERE call_type='OUTGOING'").fetchone()["c"]
    last_call = con.execute("SELECT * FROM calls ORDER BY started_at DESC, id DESC LIMIT 1").fetchone()
    last_export = con.execute("SELECT * FROM exports ORDER BY id DESC LIMIT 1").fetchone()
    con.close()
    return {
        "ok": True,
        "call_count": count,
        "incoming_count": incoming,
        "outgoing_count": outgoing,
        "last_call": dict(last_call) if last_call else None,
        "last_export": dict(last_export) if last_export else None,
        "export_interval_hours": 3,
        "server_time": now_iso(),
    }


@app.post("/api/calls/batch")
def add_batch(data: BatchIn):
    con = db()
    inserted = 0
    for item in data.calls:
        call_type = item.call_type.upper()
        if call_type not in {"INCOMING", "OUTGOING"}:
            continue
        phone = normalize_phone(item.phone_number)
        try:
            cur = con.execute(
                "INSERT OR IGNORE INTO calls(phone_number, call_type, started_at, duration_seconds, imported_at) "
                "VALUES (?,?,?,?,?)",
                (phone, call_type, item.started_at, max(0, item.duration_seconds), now_iso()),
            )
            inserted += cur.rowcount
        except sqlite3.IntegrityError:
            pass
    con.commit()
    con.close()
    return {"inserted": inserted, "received": len(data.calls)}


@app.get("/api/calls")
def list_calls(limit: int = 200):
    con = db()
    rows = con.execute(
        "SELECT * FROM calls ORDER BY started_at DESC, id DESC LIMIT ?",
        (min(max(limit, 1), 1000),),
    ).fetchall()
    con.close()
    return [dict(r) for r in rows]


@app.post("/api/export-now")
def export_now():
    return {"file_name": write_excel()}


@app.get("/api/exports")
def exports():
    con = db()
    rows = con.execute("SELECT * FROM exports ORDER BY id DESC LIMIT 50").fetchall()
    con.close()
    return [dict(r) for r in rows]


@app.get("/api/exports/{file_name}")
def download_export(file_name: str):
    safe_name = Path(file_name).name
    path = EXPORT_DIR / safe_name
    if not path.exists() or path.suffix.lower() != ".xlsx":
        raise HTTPException(status_code=404, detail="Export not found")
    return FileResponse(
        path,
        media_type="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        filename=safe_name,
    )


app.mount("/", StaticFiles(directory=WEB_DIR, html=True), name="web")
