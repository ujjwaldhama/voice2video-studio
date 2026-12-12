const $ = (id) => document.getElementById(id);
const toast = (message) => { $("toast").textContent = message; $("toast").classList.add("show"); setTimeout(()=>$("toast").classList.remove("show"),2600); };

$("audio").addEventListener("change", () => {
  const file = $("audio").files[0];
  $("file-label").textContent = file ? file.name : "Choose your voice-over";
});

async function loadHealth() {
  try {
    const r = await fetch("/api/health"); const d = await r.json();
    $("api-dot").style.background = "#b5f36b";
    $("api-status").textContent = "Local engine connected";
    $("engine-details").textContent = `FFmpeg: ${d.ffmpeg_available ? "ready" : "not detected"} · Whisper: ${d.transcription_available ? "ready" : "optional install"}`;
  } catch {
    $("api-dot").style.background = "#ef8b75"; $("api-status").textContent = "Engine unavailable";
  }
}

async function loadProjects() {
  const host = $("projects");
  try {
    const r = await fetch("/api/projects"); const projects = await r.json();
    if (!projects.length) { host.innerHTML = '<p class="muted">No projects yet. Upload a voice-over to begin.</p>'; return; }
    host.replaceChildren();
    projects.forEach(p => {
      const card = document.createElement("div"); card.className = "project-card";
      const info = document.createElement("div");
      const name = document.createElement("b"); name.textContent = p.title;
      const meta = document.createElement("small");
      const minsLeft = Math.max(0, Math.ceil((new Date(p.expires_at).getTime() - Date.now()) / 60000));
      meta.textContent = `${p.audio_name} · ${p.format === "short" ? "Shorts / Reels" : "Long video"} · ${p.style} · server copy expires in about ${minsLeft} min`;
      info.append(name, meta);
      const actions = document.createElement("div"); actions.className = "project-actions";
      const tag = document.createElement("span"); tag.className = "tag"; tag.textContent = p.status.replaceAll("_"," ");
      const transcribe = document.createElement("button"); transcribe.className = "mini-btn"; transcribe.textContent = "Transcribe";
      transcribe.addEventListener("click", () => transcribeProject(p.id, transcribe));
      actions.append(tag, transcribe); card.append(info, actions); host.append(card);
    });
  } catch { host.innerHTML = '<p class="muted">Could not load projects.</p>'; }
}

async function transcribeProject(id, button) {
  button.disabled = true; button.textContent = "Working…";
  try {
    const body = new FormData(); body.append("model_size","tiny");
    const r = await fetch(`/api/projects/${id}/transcribe`, {method:"POST",body});
    const d = await r.json();
    if (!r.ok) throw new Error(d.detail || "Transcription failed");
    const w = window.open("", "_blank");
    if (w) {
      const pre = w.document.createElement("pre"); pre.textContent = d.transcript || "(No speech detected)";
      w.document.body.append(pre);
    }
    toast("Transcription complete"); await loadProjects();
  } catch(e) { toast(e.message); }
  finally { button.disabled = false; button.textContent = "Transcribe"; }
}

$("upload-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const file = $("audio").files[0]; if (!file) return toast("Choose an audio file first.");
  const button = $("submit-btn"); button.disabled = true; button.textContent = "Uploading…";
  try {
    const body = new FormData();
    body.append("audio", file); body.append("title", $("title").value);
    body.append("format", $("format").value); body.append("style", $("style").value);
    const r = await fetch("/api/projects", {method:"POST",body}); const d = await r.json();
    if (!r.ok) throw new Error(d.detail || "Upload failed");
    toast("Voice-over uploaded. Project created."); $("audio").value = ""; $("file-label").textContent = "Choose your voice-over";
    await loadProjects();
  } catch(e) { toast(e.message); }
  finally { button.disabled = false; button.innerHTML = 'Create project <span>↗</span>'; }
});
$("refresh").addEventListener("click", loadProjects);
loadHealth(); loadProjects();
