
from __future__ import annotations

import asyncio
import json
import shutil
import uuid
from contextlib import asynccontextmanager, suppress
from datetime import datetime, timedelta, timezone
from pathlib import Path

from app.planner import build_storyboard
from fastapi import FastAPI, File, Form, HTTPException, UploadFile
from fastapi.responses import FileResponse, JSONResponse
from fastapi.staticfiles import StaticFiles


BASE_DIR = Path(__file__).resolve().parent.parent
STORAGE_DIR = BASE_DIR / "storage"
PROJECTS_DIR = STORAGE_DIR / "projects"
PROJECTS_FILE = STORAGE_DIR / "projects.json"
STATIC_DIR = BASE_DIR / "app" / "static"

# Server-side temporary storage policy.
# Downloaded phone copies are never deleted by this backend.
MAX_STORAGE_BYTES = 1 * 1024 * 1024 * 1024
MAX_UPLOAD_BYTES = 150 * 1024 * 1024
RETENTION_MINUTES = 300
CLEANUP_INTERVAL_SECONDS = 60

ALLOWED_EXTENSIONS = {
    ".wav", ".mp3", ".m4a", ".aac", ".ogg", ".flac"
}

PROJECTS_DIR.mkdir(parents=True, exist_ok=True)


def now_utc() -> datetime:
    return datetime.now(timezone.utc)


def parse_time(value: str) -> datetime:
    return datetime.fromisoformat(value.replace("Z", "+00:00"))


def read_projects() -> list[dict]:
    if not PROJECTS_FILE.exists():
        return []

    try:
        data = json.loads(
            PROJECTS_FILE.read_text(encoding="utf-8")
        )
        return data if isinstance(data, list) else []
    except (json.JSONDecodeError, OSError):
        return []


def write_projects(projects: list[dict]) -> None:
    STORAGE_DIR.mkdir(parents=True, exist_ok=True)

    temp_file = PROJECTS_FILE.with_suffix(".tmp")
    temp_file.write_text(
        json.dumps(projects, indent=2),
        encoding="utf-8"
    )
    temp_file.replace(PROJECTS_FILE)


def project_folder(project_id: str) -> Path:
    if not project_id.isalnum() or len(project_id) != 12:
        raise HTTPException(404, "Project not found.")

    return PROJECTS_DIR / project_id


def folder_size(path: Path) -> int:
    total = 0

    if not path.exists():
        return total

    for item in path.rglob("*"):
        if item.is_file():
            with suppress(OSError):
                total += item.stat().st_size

    return total


def current_storage_bytes() -> int:
    return sum(
        folder_size(folder)
        for folder in PROJECTS_DIR.iterdir()
        if folder.is_dir()
    )


def delete_project_files(project: dict) -> None:
    folder = project_folder(project["id"])

    if folder.exists():
        shutil.rmtree(folder, ignore_errors=True)


def cleanup_expired_projects() -> int:
    projects = read_projects()
    keep = []
    deleted = 0
    current = now_utc()

    for project in projects:
        try:
            expired = (
                parse_time(project["expires_at"]) <= current
            )
        except (KeyError, ValueError, TypeError):
            expired = True

        if expired:
            delete_project_files(project)
            deleted += 1
        else:
            keep.append(project)

    if deleted or len(keep) != len(projects):
        write_projects(keep)

    return deleted


async def cleanup_loop() -> None:
    while True:
        cleanup_expired_projects()
        await asyncio.sleep(CLEANUP_INTERVAL_SECONDS)


@asynccontextmanager
async def lifespan(app: FastAPI):
    task = asyncio.create_task(cleanup_loop())

    try:
        yield
    finally:
        task.cancel()

        with suppress(asyncio.CancelledError):
            await task


app = FastAPI(
    title="Voice2Video Studio",
    version="0.2.0",
    lifespan=lifespan
)

app.mount(
    "/static",
    StaticFiles(directory=STATIC_DIR),
    name="static"
)


def find_project(project_id: str) -> tuple[list[dict], dict]:
    projects = read_projects()

    project = next(
        (p for p in projects if p.get("id") == project_id),
        None
    )

    if not project:
        raise HTTPException(
            404,
            "Project not found or expired."
        )

    try:
        if parse_time(project["expires_at"]) <= now_utc():
            delete_project_files(project)

            write_projects([
                p for p in projects
                if p.get("id") != project_id
            ])

            raise HTTPException(
                410,
                "This temporary project has expired."
            )

    except (KeyError, ValueError, TypeError):
        delete_project_files(project)

        raise HTTPException(
            410,
            "This temporary project has expired."
        )

    return projects, project


@app.get("/")
async def home():
    return FileResponse(STATIC_DIR / "index.html")


@app.get("/api/health")
async def health():
    try:
        import faster_whisper
        whisper_available = True
    except ImportError:
        whisper_available = False

    return {
        "status": "ok",
        "ffmpeg_available": bool(shutil.which("ffmpeg")),
        "transcription_available": whisper_available,
        "mode": "temporary cloud/local backend foundation",
        "storage_limit_bytes": MAX_STORAGE_BYTES,
        "storage_used_bytes": current_storage_bytes(),
        "retention_minutes": RETENTION_MINUTES,
        "phone_downloads_deleted_by_server": False
    }


@app.get("/api/projects")
async def list_projects():
    cleanup_expired_projects()
    return read_projects()


@app.post("/api/projects")
async def create_project(
    audio: UploadFile = File(...),
    title: str = Form("Untitled video"),
    format: str = Form("short"),
    style: str = Form("cinematic")
):
    cleanup_expired_projects()

    original_name = Path(
        audio.filename or "voiceover"
    ).name

    suffix = Path(original_name).suffix.lower()

    if suffix not in ALLOWED_EXTENSIONS:
        raise HTTPException(
            400,
            "Unsupported audio format. Use WAV, MP3, M4A, AAC, OGG or FLAC."
        )

    project_id = uuid.uuid4().hex[:12]
    folder = project_folder(project_id)

    folder.mkdir(parents=True, exist_ok=False)

    destination = folder / f"voiceover{suffix}"
    size = 0

    try:
        with destination.open("wb") as out:
            while chunk := await audio.read(1024 * 1024):
                size += len(chunk)

                if size > MAX_UPLOAD_BYTES:
                    raise HTTPException(
                        413,
                        "Audio file is larger than 150 MB."
                    )

                if current_storage_bytes() > MAX_STORAGE_BYTES:
                    raise HTTPException(
                        507,
                        "Temporary server storage is full. Try again later."
                    )

                out.write(chunk)

    except Exception:
        shutil.rmtree(folder, ignore_errors=True)
        raise

    finally:
        await audio.close()

    if current_storage_bytes() > MAX_STORAGE_BYTES:
        shutil.rmtree(folder, ignore_errors=True)

        raise HTTPException(
            507,
            "Temporary server storage limit (1 GB) reached."
        )

    created = now_utc()
    expires = created + timedelta(
        minutes=RETENTION_MINUTES
    )

    project = {
        "id": project_id,
        "title": (title.strip() or "Untitled video")[:100],
        "format": (
            format if format in {"short", "long"}
            else "short"
        ),
        "style": (
            style if style in {
                "cinematic",
                "documentary",
                "3d",
                "energetic"
            }
            else "cinematic"
        ),
        "audio_name": original_name,
        "audio_path": str(destination.relative_to(BASE_DIR)),
        "audio_bytes": size,
        "created_at": created.isoformat(),
        "expires_at": expires.isoformat(),
        "retention_minutes": RETENTION_MINUTES,
        "transcript": None,
        "status": "audio_uploaded",
        "phone_copy_policy": "keep_phone_download_permanently",
        "final_video_path": None
    }

    projects = read_projects()
    projects.insert(0, project)
    write_projects(projects)

    return {
        "message": "Voice-over uploaded. Temporary server copy expires in 30 minutes.",
        "project": project
    }


@app.post("/api/projects/{project_id}/transcribe")
async def transcribe(
    project_id: str,
    model_size: str = Form("tiny")
):
    projects, project = find_project(project_id)

    try:
        from faster_whisper import WhisperModel
    except ImportError:
        raise HTTPException(
            501,
            "Local transcription is not installed. Run: pip install faster-whisper"
        )

    if model_size not in {"tiny", "base", "small"}:
        model_size = "tiny"

    audio_path = BASE_DIR / project["audio_path"]

    try:
        model = WhisperModel(
            model_size,
            device="cpu",
            compute_type="int8"
        )

        segments, info = model.transcribe(
            str(audio_path),
            vad_filter=True
        )

        transcript_segments = [
            {
                "start": round(segment.start, 2),
                "end": round(segment.end, 2),
                "text": segment.text.strip()
            }
            for segment in segments
        ]

        transcript = " ".join(
            segment["text"]
            for segment in transcript_segments
        ).strip()

        project["transcript"] = transcript
        project["transcript_segments"] = transcript_segments
        project["language"] = info.language
        project["status"] = "transcribed"

        write_projects(projects)

        return {
            "project_id": project_id,
            "language": info.language,
            "transcript": transcript,
            "segments": transcript_segments
        }

    except Exception as exc:
        raise HTTPException(
            500,
            f"Transcription failed: {type(exc).__name__}: {exc}"
        )


@app.post("/api/projects/{project_id}/storyboard")
async def create_storyboard(project_id: str):
    projects, project = find_project(project_id)

    transcript = project.get("transcript")

    if not transcript:
        raise HTTPException(
            400,
            "Please transcribe the voice-over first."
        )

    try:
        storyboard = build_storyboard(transcript)

        project["storyboard"] = storyboard
        project["status"] = "storyboard_ready"

        write_projects(projects)

        return {
            "message": "Storyboard created successfully.",
            "project_id": project_id,
            "storyboard": storyboard
        }

    except ValueError as exc:
        raise HTTPException(400, str(exc))


@app.get("/api/projects/{project_id}/download")
async def download_final_video(project_id: str):
    _, project = find_project(project_id)

    relative = project.get("final_video_path")

    if not relative:
        raise HTTPException(
            404,
            "Final video is not ready yet."
        )

    path = (BASE_DIR / relative).resolve()
    folder = project_folder(project_id).resolve()

    if folder not in path.parents or not path.is_file():
        raise HTTPException(
            404,
            "Final video file not found."
        )

    return FileResponse(
        path,
        media_type="video/mp4",
        filename=f"{project['title']}.mp4"
    )


@app.get("/manifest.webmanifest")
async def manifest():
    return JSONResponse({
        "name": "Voice2Video Studio",
        "short_name": "V2V Studio",
        "start_url": "/",
        "display": "standalone",
        "background_color": "#101810",
        "theme_color": "#101810",
        "icons": []
    })


@app.get("/service-worker.js")
async def service_worker():
    return FileResponse(
        STATIC_DIR / "service-worker.js",
        media_type="application/javascript"
    )
