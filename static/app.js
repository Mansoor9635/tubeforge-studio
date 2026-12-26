// TubeForge Studio v3.2.1 — Desktop & Web Client (Liquid Glass Edition)

const PREFS_KEY = "tubeforge_studio_prefs_v2";
const NON_CONVERTIBLE_EXTS = new Set(["zip", "jpg", "jpeg", "png", "webp"]);
const VIEW_META = {
  home: ["Home", "Paste any supported link to grab video, audio, or posts."],
  downloader: ["Downloader", "Inspect streams and configure resolution, format, and trim."],
  converter: ["Converter", "Transcode local media across 13 video, audio, and GIF profiles."],
  queue: ["Download Queue", "Monitor active transfers, speeds, and completed tasks."],
  history: ["History", "Search, rename, convert, download, or clean up saved files."],
  settings: ["Settings", "Theme, defaults, app updates, storage, and shortcuts."],
};

function loadPrefs() {
  try {
    return JSON.parse(localStorage.getItem(PREFS_KEY) || "{}") || {};
  } catch {
    return {};
  }
}

function savePrefs(patch) {
  const next = { ...state.prefs, ...patch };
  state.prefs = next;
  try {
    localStorage.setItem(PREFS_KEY, JSON.stringify(next));
  } catch {
    // Ignore storage quota errors
  }
}

const state = {
  appVersion: "",
  isDesktop: false,
  prefs: loadPrefs(),
  profiles: [],
  jobs: [],
  files: [],
  activeView: "home",
  queueFilter: "all",
  historyFilter: "all",
  historyQuery: "",
  selectedFileId: "",
  detectedPlatform: "youtube",
  inspectedInfo: null,
  renameFileId: "",
  eventSources: new Map(),
  pollTimers: new Map(),
  updatePollTimer: null,
};

const $ = (id) => document.getElementById(id);

const els = {
  navItems: Array.from(document.querySelectorAll(".nav-item[data-view]")),
  views: {
    home: $("view-home"),
    downloader: $("view-downloader"),
    converter: $("view-converter"),
    queue: $("view-queue"),
    history: $("view-history"),
    settings: $("view-settings"),
  },
  topbarTitle: $("topbar-title"),
  topbarSubtitle: $("topbar-subtitle"),
  statusYtDlp: $("status-ytdlp"),
  statusFfmpeg: $("status-ffmpeg"),
  btnHeaderUpdate: $("btn-header-update"),
  sidebarQueueBadge: $("sidebar-queue-badge"),
  sidebarHistoryCount: $("sidebar-history-count"),
  sidebarStorageUsed: $("sidebar-storage-used"),
  sidebarStorageFill: $("sidebar-storage-fill"),
  sidebarStorageFree: $("sidebar-storage-free"),
  btnThemeToggle: $("btn-theme-toggle"),
  themeToggleLabel: $("theme-toggle-label"),
  toastRegion: $("toast-region"),
  // Update bar
  updateBanner: $("update-banner"),
  updateBannerTitle: $("update-banner-title"),
  updateBannerMeta: $("update-banner-meta"),
  btnInstallUpdate: $("btn-install-update"),
  linkDownloadUpdate: $("link-download-update"),
  btnDismissUpdate: $("btn-dismiss-update"),
  updateProgressWrap: $("update-progress-wrap"),
  updateProgressLabel: $("update-progress-label"),
  updateProgressPct: $("update-progress-pct"),
  updateProgressFill: $("update-progress-fill"),
  // Home
  homeUrlForm: $("home-url-form"),
  homeUrlInput: $("home-url-input"),
  homeBtnClear: $("home-btn-clear"),
  homeBtnPaste: $("home-btn-paste"),
  homePlatformChip: $("home-platform-chip"),
  homeRecentList: $("home-recent-list"),
  homeQueueList: $("home-queue-list"),
  homeStorageUsed: $("home-storage-used"),
  homeStorageFree: $("home-storage-free"),
  homeStorageFiles: $("home-storage-files"),
  homeStorageFill: $("home-storage-fill"),
  // Downloader
  ytInspectForm: $("yt-inspect-form"),
  ytUrlInput: $("yt-url-input"),
  btnClearUrl: $("btn-clear-url"),
  btnPasteUrl: $("btn-paste-url"),
  btnInspectUrl: $("btn-inspect-url"),
  detectedPlatformBadge: $("detected-platform-badge"),
  ytEmptyPreview: $("yt-empty-preview"),
  ytLoadingSkeleton: $("yt-loading-skeleton"),
  ytPreviewCard: $("yt-preview-card"),
  ytThumb: $("yt-thumb"),
  ytDurationBadge: $("yt-duration-badge"),
  ytTitle: $("yt-title"),
  ytPlatformPill: $("yt-platform-pill"),
  ytUploader: $("yt-uploader"),
  ytViews: $("yt-views"),
  ytMaxRes: $("yt-max-res"),
  ytDescription: $("yt-description"),
  ytDownloadForm: $("yt-download-form"),
  ytModeRadios: Array.from(document.querySelectorAll('input[name="yt-mode"]')),
  ytQualityGroup: $("yt-quality-group"),
  ytQualityChips: $("yt-quality-chips"),
  ytQuality: $("yt-quality"),
  ytFormat: $("yt-format"),
  ytPresetGroup: $("yt-preset-group"),
  ytPreset: $("yt-preset"),
  ytBitrateGroup: $("yt-bitrate-group"),
  ytBitrate: $("yt-bitrate"),
  ytStart: $("yt-start"),
  ytEnd: $("yt-end"),
  ytCompatRow: $("yt-compat-row"),
  ytCompatReencode: $("yt-compat-reencode"),
  dlDestPath: $("dl-dest-path"),
  btnStartYt: $("btn-start-yt"),
  // Converter
  dropZone: $("drop-zone"),
  fileUploadInput: $("file-upload-input"),
  uploadProgressWrap: $("upload-progress-wrap"),
  uploadProgressLabel: $("upload-progress-label"),
  uploadProgressPct: $("upload-progress-pct"),
  uploadProgressFill: $("upload-progress-fill"),
  convSourceSelect: $("conv-source-select"),
  sourceProbeCard: $("source-probe-card"),
  probeFilename: $("probe-filename"),
  probeSize: $("probe-size"),
  probeDuration: $("probe-duration"),
  probeVideo: $("probe-video"),
  probeAudio: $("probe-audio"),
  probeBitrate: $("probe-bitrate"),
  probeNotice: $("probe-notice"),
  convertForm: $("convert-form"),
  convFormat: $("conv-format"),
  convFormatDesc: $("conv-format-desc"),
  convResolutionGroup: $("conv-resolution-group"),
  convResolution: $("conv-resolution"),
  convPresetGroup: $("conv-preset-group"),
  convPreset: $("conv-preset"),
  convBitrateGroup: $("conv-bitrate-group"),
  convBitrate: $("conv-bitrate"),
  convFpsGroup: $("conv-fps-group"),
  convFps: $("conv-fps"),
  convStart: $("conv-start"),
  convEnd: $("conv-end"),
  convMuteRow: $("conv-mute-row"),
  convMute: $("conv-mute"),
  btnStartConvert: $("btn-start-convert"),
  // Queue & History
  allJobsList: $("all-jobs-list"),
  historySearch: $("history-search"),
  libraryFilesList: $("library-files-list"),
  // Settings
  prefDefaultQuality: $("pref-default-quality"),
  prefDefaultFormat: $("pref-default-format"),
  prefReduceTransparency: $("pref-reduce-transparency"),
  settingsVersionMeta: $("settings-version-meta"),
  settingsStorageMeta: $("settings-storage-meta"),
  settingsStoragePill: $("settings-storage-pill"),
  btnSettingsCheckUpdate: $("btn-settings-check-update"),
  // Rename dialog
  renameDialog: $("rename-dialog"),
  renameForm: $("rename-form"),
  renameInput: $("rename-input"),
  renameCancel: $("rename-cancel"),
};

function escapeHtml(text) {
  return String(text ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function formatBytes(bytes) {
  if (bytes == null || Number.isNaN(bytes)) return "-";
  if (bytes < 1024) return `${bytes} B`;
  const units = ["KB", "MB", "GB", "TB"];
  let val = bytes / 1024;
  let i = 0;
  while (val >= 1024 && i < units.length - 1) {
    val /= 1024;
    i += 1;
  }
  return `${val.toFixed(val >= 100 ? 0 : 1)} ${units[i]}`;
}

function formatShortDate(iso) {
  if (!iso) return "";
  try {
    const d = new Date(iso);
    return d.toLocaleDateString(undefined, { month: "short", day: "numeric" });
  } catch {
    return "";
  }
}

function showToast(message, type = "info") {
  const toast = document.createElement("div");
  toast.className = `toast toast--${type}`;
  toast.innerHTML = `<span>${escapeHtml(message)}</span>`;
  const dismiss = document.createElement("button");
  dismiss.type = "button";
  dismiss.className = "btn btn--quiet btn--sm";
  dismiss.textContent = "Dismiss";
  dismiss.addEventListener("click", () => toast.remove());
  toast.appendChild(dismiss);
  els.toastRegion.prepend(toast);
  setTimeout(() => toast.remove(), 6000);
}

async function apiFetch(url, options = {}) {
  const resp = await fetch(url, options);
  const ct = resp.headers.get("content-type") || "";
  const data = ct.includes("application/json") ? await resp.json() : await resp.text();
  if (!resp.ok) {
    const detail = typeof data === "object" && data?.detail ? data.detail : String(data || resp.statusText);
    throw new Error(detail);
  }
  return data;
}

function applyTheme(theme) {
  const resolved = theme === "light" ? "light" : "dark";
  document.documentElement.setAttribute("data-theme", resolved);
  const metaTheme = document.querySelector('meta[name="theme-color"]');
  if (metaTheme) metaTheme.setAttribute("content", resolved === "light" ? "#F5F6F8" : "#0E0F12");
  els.themeToggleLabel.textContent = resolved === "dark" ? "Light mode" : "Dark mode";
  document.querySelectorAll("[data-theme-choice]").forEach((btn) => {
    btn.classList.toggle("is-active", btn.dataset.themeChoice === resolved);
  });
  savePrefs({ theme: resolved });
}

function applyGlass(reduceTransparency) {
  const off = Boolean(reduceTransparency);
  document.documentElement.setAttribute("data-glass", off ? "off" : "on");
  if (els.prefReduceTransparency) els.prefReduceTransparency.checked = off;
  savePrefs({ reduceTransparency: off });
}

function switchView(viewName) {
  if (!els.views[viewName]) return;
  state.activeView = viewName;
  els.navItems.forEach((btn) => {
    const active = btn.dataset.view === viewName;
    btn.classList.toggle("is-active", active);
    btn.setAttribute("aria-selected", active ? "true" : "false");
    btn.tabIndex = active ? 0 : -1;
  });
  Object.entries(els.views).forEach(([k, panel]) => {
    panel.hidden = k !== viewName;
    panel.classList.toggle("is-active", k === viewName);
  });
  const [title, sub] = VIEW_META[viewName] || ["TubeForge Studio", ""];
  els.topbarTitle.textContent = title;
  els.topbarSubtitle.textContent = sub;
}

function detectPlatform(rawUrl) {
  try {
    const host = new URL(rawUrl.trim()).hostname.toLowerCase();
    if (host.includes("instagram.com") || host.includes("instagr.am")) return "instagram";
    if (host.includes("facebook.com") || host.includes("fb.watch")) return "facebook";
    if (host.includes("youtube.com") || host.includes("youtu.be") || host.includes("youtube-nocookie.com")) return "youtube";
  } catch {
    // Incomplete URL while typing
  }
  return null;
}

function updatePlatformChip(chipEl, platform) {
  if (!chipEl) return;
  chipEl.classList.remove("is-hidden", "platform-chip--yt", "platform-chip--ig", "platform-chip--fb");
  if (!platform) {
    chipEl.classList.add("is-hidden");
    return;
  }
  if (platform === "instagram") {
    chipEl.textContent = "Instagram";
    chipEl.classList.add("platform-chip--ig");
  } else if (platform === "facebook") {
    chipEl.textContent = "Facebook";
    chipEl.classList.add("platform-chip--fb");
  } else {
    chipEl.textContent = "YouTube";
    chipEl.classList.add("platform-chip--yt");
  }
}

function syncUrlInputs(val, source) {
  if (source !== "home") els.homeUrlInput.value = val;
  if (source !== "dl") els.ytUrlInput.value = val;
  const hasVal = val.trim().length > 0;
  els.homeBtnClear.classList.toggle("is-hidden", !hasVal);
  els.btnClearUrl.classList.toggle("is-hidden", !hasVal);
  const plat = detectPlatform(val);
  updatePlatformChip(els.homePlatformChip, plat);
  updatePlatformChip(els.detectedPlatformBadge, plat);
  if (plat) {
    state.detectedPlatform = plat;
    populateDownloadFormats();
  }
}

function renderQualityChips(choices, selected) {
  const labels = { best: "Best", "2160": "4K", "1440": "2K", "1080": "1080p", "720": "720p", "480": "480p", "360": "360p" };
  els.ytQuality.innerHTML = choices.map((q) => `<option value="${escapeHtml(q)}">${escapeHtml(q)}</option>`).join("");
  els.ytQuality.value = choices.includes(selected) ? selected : choices[0] || "best";
  els.ytQualityChips.innerHTML = choices
    .map(
      (q) =>
        `<button type="button" class="choice-chip ${q === els.ytQuality.value ? "is-selected" : ""}" data-quality-value="${escapeHtml(q)}">${escapeHtml(labels[q] || `${q}p`)}</button>`
    )
    .join("");
}

function populateDownloadFormats() {
  const mode = els.ytModeRadios.find((r) => r.checked)?.value || "video";
  const matching = state.profiles.filter((p) => (mode === "audio" ? p.kind === "audio" : p.kind !== "audio"));
  const activePlatform = state.inspectedInfo?.platform || state.detectedPlatform;
  const isMeta = activePlatform === "instagram" || activePlatform === "facebook";
  const isImageOrCarousel = isMeta && ["image", "carousel"].includes(state.inspectedInfo?.media_type);

  const prev = els.ytFormat.value;
  let html = "";
  if (isMeta && mode === "video") {
    html += `<option value="original">Original (photo / video / ZIP)</option>`;
  }
  html += matching.map((p) => `<option value="${escapeHtml(p.key)}">${escapeHtml(p.label)}</option>`).join("");
  els.ytFormat.innerHTML = html;

  const defaultFmt = state.prefs.defaultFormat || "mp4";
  if (isImageOrCarousel && mode === "video") {
    els.ytFormat.value = "original";
  } else if (els.ytFormat.querySelector(`option[value="${prev}"]`)) {
    els.ytFormat.value = prev;
  } else if (els.ytFormat.querySelector(`option[value="${defaultFmt}"]`)) {
    els.ytFormat.value = defaultFmt;
  } else {
    els.ytFormat.value = mode === "audio" ? "mp3" : isMeta ? "original" : "mp4";
  }

  els.ytQualityGroup.classList.toggle("is-hidden", mode === "audio" || isImageOrCarousel);
  syncDownloadControls();
}

function syncDownloadControls() {
  const isOriginal = els.ytFormat.value === "original";
  const profile = state.profiles.find((p) => p.key === els.ytFormat.value);
  const mode = els.ytModeRadios.find((r) => r.checked)?.value || "video";
  const isMeta = ["instagram", "facebook"].includes(state.inspectedInfo?.platform);
  const isImageOrCarousel = isMeta && ["image", "carousel"].includes(state.inspectedInfo?.media_type);
  els.ytBitrateGroup.classList.toggle("is-hidden", isOriginal || !profile?.supports_audio_bitrate);
  els.ytPresetGroup.classList.toggle("is-hidden", isOriginal || mode === "audio" || els.ytFormat.value === "gif");
  els.ytCompatRow.classList.toggle("is-hidden", isOriginal || mode === "audio" || isImageOrCarousel);
}

function populateConverterFormats(probe = null) {
  const audioOnly = Boolean(probe && !probe.video_codec);
  const noAudio = Boolean(probe && !probe.audio_codec);
  const prev = els.convFormat.value;
  const groups = [
    { label: "Video", items: state.profiles.filter((p) => p.kind === "video") },
    { label: "Animation", items: state.profiles.filter((p) => p.kind === "animation") },
    { label: "Audio", items: state.profiles.filter((p) => p.kind === "audio") },
  ];
  els.convFormat.innerHTML = groups
    .map(
      (g) =>
        `<optgroup label="${escapeHtml(g.label)}">${g.items
          .map((p) => {
            const disabled = (audioOnly && p.kind !== "audio") || (noAudio && p.kind === "audio");
            return `<option value="${escapeHtml(p.key)}" ${disabled ? "disabled" : ""}>${escapeHtml(p.label)}</option>`;
          })
          .join("")}</optgroup>`
    )
    .join("");
  const enabled = Array.from(els.convFormat.options).filter((o) => !o.disabled);
  els.convFormat.value = enabled.some((o) => o.value === prev) ? prev : audioOnly ? "mp3" : enabled[0]?.value || "mp4";
  syncConverterControls();
}

function syncConverterControls() {
  const profile = state.profiles.find((p) => p.key === els.convFormat.value);
  if (!profile) return;
  els.convFormatDesc.textContent = profile.description;
  const isAudio = profile.kind === "audio";
  const isGif = profile.kind === "animation";
  els.convResolutionGroup.classList.toggle("is-hidden", !profile.supports_resolution);
  els.convPresetGroup.classList.toggle("is-hidden", isAudio || isGif);
  els.convFpsGroup.classList.toggle("is-hidden", isAudio);
  els.convMuteRow.classList.toggle("is-hidden", isAudio || isGif);
  els.convBitrateGroup.classList.toggle("is-hidden", !profile.supports_audio_bitrate || els.convMute.checked);
}

function renderJobRow(job, compact = false) {
  const isTerminal = ["completed", "failed", "cancelled"].includes(job.status);
  const tagCls =
    job.status === "completed"
      ? "status-tag--completed"
      : job.status === "failed"
        ? "status-tag--failed"
        : job.status === "cancelled"
          ? "status-tag--cancelled"
          : "";
  const fillCls = job.status === "completed" ? "progress-fill--done" : job.status === "failed" ? "progress-fill--error" : "";

  const meta = [job.stage_label];
  if (job.speed) meta.push(job.speed);
  if (job.eta) meta.push(`ETA ${job.eta}`);
  if (job.status === "completed" && job.output_size_bytes != null) {
    if (job.source_size_bytes) {
      const pctDiff = Math.round(((job.output_size_bytes - job.source_size_bytes) / job.source_size_bytes) * 100);
      meta.push(`${formatBytes(job.source_size_bytes)} → ${formatBytes(job.output_size_bytes)} (${pctDiff > 0 ? "+" : ""}${pctDiff}%)`);
    } else {
      meta.push(formatBytes(job.output_size_bytes));
    }
  }
  if (job.error) meta.push(job.error);

  const thumb = job.thumbnail
    ? `<img class="row-thumb" src="${escapeHtml(job.thumbnail)}" alt="">`
    : `<span class="row-ext-tile">${escapeHtml((job.target_format || "dl").slice(0, 4))}</span>`;

  let actions = "";
  if (!compact) {
    if (!isTerminal) {
      actions = `<button class="btn btn--danger btn--sm" type="button" data-action="cancel-job" data-job-id="${escapeHtml(job.job_id)}">Cancel</button>`;
    } else {
      if (job.status === "completed" && job.output_file_id) {
        actions += `<a class="btn btn--secondary btn--sm" href="/api/media/files/${encodeURIComponent(job.output_file_id)}/download">Save</a>`;
        const ext = String(job.output_filename || "").split(".").pop().toLowerCase();
        if (!NON_CONVERTIBLE_EXTS.has(ext)) {
          actions += `<button class="btn btn--quiet btn--sm" type="button" data-action="convert-file" data-file-id="${escapeHtml(job.output_file_id)}">Convert</button>`;
        }
      }
      actions += `<button class="btn btn--quiet btn--sm" type="button" data-action="delete-job" data-job-id="${escapeHtml(job.job_id)}">Remove</button>`;
    }
  }

  return `
    <article class="job-row">
      <div class="job-head">
        ${thumb}
        <div class="row-body">
          <p class="row-title">${escapeHtml(job.title)}</p>
          <p class="row-meta">${escapeHtml(meta.join(" · "))}</p>
        </div>
        <span class="status-tag ${tagCls}">${escapeHtml(job.status)}</span>
        <div class="row-actions">${actions}</div>
      </div>
      <div>
        <div class="progress-meta">
          <span>${escapeHtml(String(job.target_format || "").toUpperCase())}</span>
          <span class="tabular">${Math.round(job.progress || 0)}%</span>
        </div>
        <div class="progress-track"><div class="progress-fill ${fillCls}" style="width:${Math.min(100, Math.max(0, job.progress || 0))}%"></div></div>
      </div>
    </article>`;
}

function renderJobs() {
  const activeJobs = state.jobs.filter((j) => !["completed", "failed", "cancelled"].includes(j.status));
  els.sidebarQueueBadge.textContent = String(activeJobs.length);
  els.sidebarQueueBadge.classList.toggle("is-hidden", activeJobs.length === 0);

  // Home active queue preview
  if (activeJobs.length > 0) {
    els.homeQueueList.innerHTML = activeJobs.slice(0, 3).map((j) => renderJobRow(j, true)).join("");
  } else if (state.jobs.length > 0) {
    els.homeQueueList.innerHTML = state.jobs.slice(0, 2).map((j) => renderJobRow(j, true)).join("");
  } else {
    els.homeQueueList.innerHTML = `<div class="empty-state">No active downloads yet.</div>`;
  }

  // Full queue view
  const filtered = state.jobs.filter((j) => {
    if (state.queueFilter === "active") return !["completed", "failed", "cancelled"].includes(j.status);
    if (state.queueFilter === "completed") return j.status === "completed";
    if (state.queueFilter === "failed") return j.status === "failed" || j.status === "cancelled";
    return true;
  });
  els.allJobsList.innerHTML = filtered.length
    ? filtered.map((j) => renderJobRow(j, false)).join("")
    : `<div class="empty-state">No jobs match this filter.</div>`;
}

function renderFileRow(f, compact = false) {
  const summary = [f.ext?.toUpperCase(), formatBytes(f.size_bytes), formatShortDate(f.created_at)].filter(Boolean);
  if (f.probe?.duration_string) summary.unshift(f.probe.duration_string);
  if (f.probe?.width && f.probe?.height) summary.push(`${f.probe.width}×${f.probe.height}`);
  const canConvert = !NON_CONVERTIBLE_EXTS.has(String(f.ext || "").toLowerCase());

  const actions = compact
    ? `<a class="btn btn--quiet btn--sm" href="/api/media/files/${encodeURIComponent(f.file_id)}/download">Open</a>`
    : `
      <a class="btn btn--secondary btn--sm" href="/api/media/files/${encodeURIComponent(f.file_id)}/download">Save</a>
      <button class="btn btn--quiet btn--sm" type="button" data-action="rename-file" data-file-id="${escapeHtml(f.file_id)}">Rename</button>
      ${canConvert ? `<button class="btn btn--quiet btn--sm" type="button" data-action="convert-file" data-file-id="${escapeHtml(f.file_id)}">Convert</button>` : ""}
      <button class="btn btn--danger btn--sm" type="button" data-action="delete-file" data-file-id="${escapeHtml(f.file_id)}">Delete</button>
    `;

  return `
    <article class="media-row">
      <span class="row-ext-tile">${escapeHtml((f.ext || "file").slice(0, 4))}</span>
      <div class="row-body">
        <p class="row-title">${escapeHtml(f.filename)}</p>
        <p class="row-meta">${escapeHtml(summary.join(" · "))}</p>
      </div>
      <div class="row-actions">${actions}</div>
    </article>`;
}

function renderFiles() {
  els.sidebarHistoryCount.textContent = String(state.files.length);

  // Home recent list
  els.homeRecentList.innerHTML = state.files.length
    ? state.files.slice(0, 5).map((f) => renderFileRow(f, true)).join("")
    : `<div class="empty-state">Downloaded and converted files will show up here.</div>`;

  // Converter dropdown
  const convertible = state.files.filter((f) => !NON_CONVERTIBLE_EXTS.has(String(f.ext || "").toLowerCase()));
  const prev = state.selectedFileId || els.convSourceSelect.value;
  els.convSourceSelect.innerHTML =
    `<option value="">Select a media file...</option>` +
    convertible.map((f) => `<option value="${escapeHtml(f.file_id)}">${escapeHtml(f.filename)} (${escapeHtml(formatBytes(f.size_bytes))})</option>`).join("");
  if (convertible.some((f) => f.file_id === prev)) {
    els.convSourceSelect.value = prev;
  } else if (state.selectedFileId) {
    state.selectedFileId = "";
    els.sourceProbeCard.classList.add("is-hidden");
    els.btnStartConvert.disabled = true;
  }

  // History filtered + search
  const q = state.historyQuery.trim().toLowerCase();
  const filtered = state.files.filter((f) => {
    if (state.historyFilter !== "all" && f.source !== state.historyFilter) return false;
    if (q && !f.filename.toLowerCase().includes(q) && !String(f.ext || "").toLowerCase().includes(q)) return false;
    return true;
  });
  els.libraryFilesList.innerHTML = filtered.length
    ? filtered.map((f) => renderFileRow(f, false)).join("")
    : `<div class="empty-state">No saved files match your filter.</div>`;
}

async function refreshStorage() {
  try {
    const st = await apiFetch("/api/storage");
    const used = formatBytes(st.workspace_bytes);
    const free = formatBytes(st.disk_free_bytes);
    const pct = st.disk_total_bytes > 0 && st.workspace_bytes > 0
      ? Math.min(100, Math.max(1.5, (st.workspace_bytes / st.disk_total_bytes) * 100))
      : 0;
    els.sidebarStorageUsed.textContent = used;
    els.sidebarStorageFree.textContent = `${free} free on disk`;
    els.sidebarStorageFill.style.width = `${pct.toFixed(1)}%`;
    els.homeStorageUsed.textContent = used;
    els.homeStorageFree.textContent = `${free} free`;
    els.homeStorageFiles.textContent = `${st.file_count} file${st.file_count === 1 ? "" : "s"}`;
    els.homeStorageFill.style.width = `${pct.toFixed(1)}%`;
    els.settingsStorageMeta.textContent = `${used} used across ${st.file_count} files · ${free} free in ${st.data_dir}`;
    els.settingsStoragePill.textContent = used;
    els.dlDestPath.textContent = st.data_dir;
  } catch {
    // Non-fatal
  }
}

function upsertJob(job) {
  const idx = state.jobs.findIndex((j) => j.job_id === job.job_id);
  if (idx >= 0) state.jobs[idx] = job;
  else state.jobs.unshift(job);
  renderJobs();
}

function stopTrackingJob(jobId) {
  const es = state.eventSources.get(jobId);
  if (es) { es.close(); state.eventSources.delete(jobId); }
  const tm = state.pollTimers.get(jobId);
  if (tm) { clearInterval(tm); state.pollTimers.delete(jobId); }
}

function trackJob(jobId) {
  if (state.eventSources.has(jobId)) return;
  const es = new EventSource(`/api/jobs/${encodeURIComponent(jobId)}/events`);
  state.eventSources.set(jobId, es);
  es.onmessage = async (evt) => {
    try {
      const updated = JSON.parse(evt.data);
      upsertJob(updated);
      if (["completed", "failed", "cancelled"].includes(updated.status)) {
        stopTrackingJob(jobId);
        await Promise.all([refreshFiles(), refreshStorage()]);
        if (updated.status === "completed") showToast(`Finished: ${updated.output_filename || updated.title}`, "success");
        else if (updated.status === "failed") showToast(`Failed: ${updated.error || "Unknown error"}`, "error");
      }
    } catch {
      // ignore malformed tick
    }
  };
  es.onerror = () => {
    es.close();
    state.eventSources.delete(jobId);
    if (!state.pollTimers.has(jobId)) {
      state.pollTimers.set(
        jobId,
        setInterval(async () => {
          try {
            const job = await apiFetch(`/api/jobs/${encodeURIComponent(jobId)}`);
            upsertJob(job);
            if (["completed", "failed", "cancelled"].includes(job.status)) {
              stopTrackingJob(jobId);
              await Promise.all([refreshFiles(), refreshStorage()]);
            }
          } catch {
            stopTrackingJob(jobId);
          }
        }, 1500)
      );
    }
  };
}

async function refreshJobs() {
  state.jobs = await apiFetch("/api/jobs");
  renderJobs();
  state.jobs.filter((j) => !["completed", "failed", "cancelled"].includes(j.status)).forEach((j) => trackJob(j.job_id));
}

async function refreshFiles() {
  state.files = await apiFetch("/api/media/files");
  renderFiles();
}

async function inspectUrl(rawUrl, jumpToDownloader = true) {
  const url = rawUrl.trim();
  if (!url) {
    showToast("Paste a YouTube, Instagram, or Facebook link first.", "error");
    return;
  }
  syncUrlInputs(url, "inspect");
  if (jumpToDownloader) switchView("downloader");

  els.btnInspectUrl.disabled = true;
  els.btnInspectUrl.textContent = "Inspecting...";
  els.ytEmptyPreview.classList.add("is-hidden");
  els.ytPreviewCard.classList.add("is-hidden");
  els.ytLoadingSkeleton.classList.remove("is-hidden");

  try {
    const info = await apiFetch("/api/media/inspect", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ url }),
    });
    state.inspectedInfo = info;
    state.detectedPlatform = info.platform || "youtube";
    updatePlatformChip(els.detectedPlatformBadge, state.detectedPlatform);
    updatePlatformChip(els.homePlatformChip, state.detectedPlatform);

    els.ytThumb.src = info.thumbnail || "";
    els.ytThumb.alt = info.title;
    els.ytDurationBadge.textContent = info.media_type === "carousel" ? `${info.item_count} items` : info.media_type === "image" ? "Photo" : info.duration_string || "Video";
    els.ytTitle.textContent = info.title;
    els.ytPlatformPill.textContent = info.platform === "instagram" ? "Instagram" : info.platform === "facebook" ? "Facebook" : "YouTube";
    els.ytPlatformPill.classList.remove("is-hidden");
    els.ytUploader.textContent = info.uploader || info.platform;
    els.ytViews.textContent = info.view_count != null ? `${Number(info.view_count).toLocaleString()} views` : "Public";
    const highest = info.quality_choices.find((q) => q !== "best");
    els.ytMaxRes.textContent = info.media_type === "carousel" ? `${info.item_count} items (ZIP)` : info.media_type === "image" ? "Image" : highest ? `Up to ${highest}p` : "Ready";
    els.ytDescription.textContent = info.description || "";

    renderQualityChips(info.quality_choices, state.prefs.defaultQuality || "1080");
    populateDownloadFormats();
    els.ytLoadingSkeleton.classList.add("is-hidden");
    els.ytPreviewCard.classList.remove("is-hidden");
  } catch (err) {
    els.ytLoadingSkeleton.classList.add("is-hidden");
    els.ytEmptyPreview.classList.remove("is-hidden");
    showToast(err.message, "error");
  } finally {
    els.btnInspectUrl.disabled = false;
    els.btnInspectUrl.textContent = "Inspect link";
  }
}

async function selectSourceFile(fileId) {
  state.selectedFileId = fileId;
  els.convSourceSelect.value = fileId;
  if (!fileId) {
    els.sourceProbeCard.classList.add("is-hidden");
    els.btnStartConvert.disabled = true;
    populateConverterFormats(null);
    return;
  }
  try {
    const probe = await apiFetch(`/api/media/files/${encodeURIComponent(fileId)}/probe`);
    els.probeFilename.textContent = probe.filename;
    els.probeSize.textContent = formatBytes(probe.size_bytes);
    els.probeDuration.textContent = probe.duration_string || "-";
    els.probeVideo.textContent = probe.video_codec ? `${probe.video_codec}${probe.width && probe.height ? ` (${probe.width}×${probe.height})` : ""}${probe.fps ? ` @ ${probe.fps}fps` : ""}` : "None (audio only)";
    els.probeAudio.textContent = probe.audio_codec ? `${probe.audio_codec}${probe.sample_rate ? ` · ${probe.sample_rate} Hz` : ""}` : "None (silent)";
    els.probeBitrate.textContent = probe.bitrate_kbps ? `${probe.bitrate_kbps} kb/s` : "Variable";
    if (!probe.video_codec) {
      els.probeNotice.textContent = "Audio-only source: video formats are disabled.";
      els.probeNotice.classList.remove("is-hidden");
    } else if (!probe.audio_codec) {
      els.probeNotice.textContent = "No audio stream detected: audio extraction formats are disabled.";
      els.probeNotice.classList.remove("is-hidden");
    } else {
      els.probeNotice.classList.add("is-hidden");
    }
    els.sourceProbeCard.classList.remove("is-hidden");
    els.btnStartConvert.disabled = false;
    populateConverterFormats(probe);
  } catch (err) {
    showToast(err.message, "error");
    els.btnStartConvert.disabled = true;
  }
}

function uploadMediaFile(file) {
  const fd = new FormData();
  fd.append("file", file);
  els.uploadProgressWrap.classList.remove("is-hidden");
  els.uploadProgressLabel.textContent = `Uploading ${file.name}...`;
  els.uploadProgressPct.textContent = "0%";
  els.uploadProgressFill.style.width = "0%";

  const xhr = new XMLHttpRequest();
  xhr.open("POST", "/api/media/upload");
  xhr.upload.onprogress = (evt) => {
    if (evt.lengthComputable) {
      const pct = Math.round((evt.loaded / evt.total) * 100);
      els.uploadProgressPct.textContent = `${pct}%`;
      els.uploadProgressFill.style.width = `${pct}%`;
      if (pct === 100) els.uploadProgressLabel.textContent = "Inspecting streams...";
    }
  };
  xhr.onload = async () => {
    els.uploadProgressWrap.classList.add("is-hidden");
    try {
      const data = JSON.parse(xhr.responseText || "{}");
      if (xhr.status >= 200 && xhr.status < 300) {
        showToast(`Imported ${data.filename}`, "success");
        await Promise.all([refreshFiles(), refreshStorage()]);
        await selectSourceFile(data.file_id);
      } else {
        showToast(data.detail || "Upload failed.", "error");
      }
    } catch {
      showToast("Unexpected server response.", "error");
    }
  };
  xhr.onerror = () => {
    els.uploadProgressWrap.classList.add("is-hidden");
    showToast("Network error during upload.", "error");
  };
  xhr.send(fd);
}

// Updates
function renderUpdateBanner(info) {
  if (!info || !info.update_available) {
    els.updateBanner.classList.add("is-hidden");
    return;
  }
  els.updateBannerTitle.textContent = `TubeForge Studio v${info.latest_version} available`;
  const parts = [`Installed v${info.current_version}`];
  if (info.asset_size_bytes) parts.push(formatBytes(info.asset_size_bytes));
  els.updateBannerMeta.textContent = parts.join(" · ");
  els.btnInstallUpdate.classList.toggle("is-hidden", !info.can_auto_install);
  els.linkDownloadUpdate.href = info.release_url || "#";
  els.linkDownloadUpdate.classList.toggle("is-hidden", info.can_auto_install);
  els.updateBanner.classList.remove("is-hidden");
  els.btnHeaderUpdate.textContent = `Update v${info.latest_version}`;
  els.btnHeaderUpdate.classList.add("has-update");
  els.settingsVersionMeta.textContent = `v${info.latest_version} is available (currently running v${info.current_version}).`;
}

async function checkForAppUpdates(silent = false) {
  if (!silent) els.btnSettingsCheckUpdate.disabled = true;
  try {
    const info = await apiFetch("/api/update/check");
    if (info.update_available) {
      renderUpdateBanner(info);
      if (!silent) showToast(`v${info.latest_version} is available!`, "success");
    } else {
      els.btnHeaderUpdate.textContent = `v${info.current_version}`;
      els.btnHeaderUpdate.classList.remove("has-update");
      els.settingsVersionMeta.textContent = `You're on the latest version (v${info.current_version}).`;
      if (!silent) showToast(`Up to date (v${info.current_version}).`, "info");
    }
  } catch (err) {
    if (!silent) showToast(`Update check failed: ${err.message}`, "error");
  } finally {
    els.btnSettingsCheckUpdate.disabled = false;
  }
}

async function startUpdateInstall() {
  els.btnInstallUpdate.disabled = true;
  els.btnDismissUpdate.classList.add("is-hidden");
  els.updateProgressWrap.classList.remove("is-hidden");
  els.updateProgressFill.classList.remove("progress-fill--done", "progress-fill--error");
  try {
    await apiFetch("/api/update/install", { method: "POST" });
    if (state.updatePollTimer) clearInterval(state.updatePollTimer);
    state.updatePollTimer = setInterval(async () => {
      try {
        const st = await apiFetch("/api/update/status");
        const pct = Math.max(0, Math.min(100, Number(st.progress || 0)));
        els.updateProgressLabel.textContent = st.message || "Updating...";
        els.updateProgressPct.textContent = `${Math.round(pct)}%`;
        els.updateProgressFill.style.width = `${pct}%`;
        if (st.status === "launching") {
          clearInterval(state.updatePollTimer);
          els.updateProgressFill.classList.add("progress-fill--done");
          showToast("Installer launched — app will restart automatically.", "success");
        } else if (st.status === "error") {
          clearInterval(state.updatePollTimer);
          els.updateProgressFill.classList.add("progress-fill--error");
          els.btnInstallUpdate.disabled = false;
          els.btnDismissUpdate.classList.remove("is-hidden");
          showToast(`Update failed: ${st.error || "Unknown error"}`, "error");
        }
      } catch {
        clearInterval(state.updatePollTimer);
      }
    }, 350);
  } catch (err) {
    els.updateProgressWrap.classList.add("is-hidden");
    els.btnInstallUpdate.disabled = false;
    els.btnDismissUpdate.classList.remove("is-hidden");
    showToast(err.message, "error");
  }
}

// Event bindings
els.navItems.forEach((btn) => btn.addEventListener("click", () => switchView(btn.dataset.view)));
document.querySelectorAll("[data-jump-view]").forEach((btn) => btn.addEventListener("click", () => switchView(btn.dataset.jumpView)));
document.querySelectorAll("[data-quick-platform]").forEach((btn) => {
  btn.addEventListener("click", () => {
    const plat = btn.dataset.quickPlatform;
    if (plat === "converter") { switchView("converter"); return; }
    const hints = {
      youtube: "Paste YouTube link (watch, youtu.be, shorts)...",
      instagram: "Paste public Instagram link (/p/, /reel/, /tv/)...",
      facebook: "Paste public Facebook link (fb.watch, /reel/, /posts/, /stories/)...",
    };
    if (hints[plat]) els.homeUrlInput.placeholder = hints[plat];
    els.homeUrlInput.focus();
  });
});

els.btnThemeToggle.addEventListener("click", () => {
  applyTheme(document.documentElement.getAttribute("data-theme") === "dark" ? "light" : "dark");
});
document.querySelectorAll("[data-theme-choice]").forEach((btn) => {
  btn.addEventListener("click", () => applyTheme(btn.dataset.themeChoice));
});

els.homeUrlInput.addEventListener("input", () => syncUrlInputs(els.homeUrlInput.value, "home"));
els.ytUrlInput.addEventListener("input", () => { state.inspectedInfo = null; syncUrlInputs(els.ytUrlInput.value, "dl"); });
els.homeBtnClear.addEventListener("click", () => { state.inspectedInfo = null; syncUrlInputs("", "clear"); els.homeUrlInput.focus(); });
els.btnClearUrl.addEventListener("click", () => { state.inspectedInfo = null; syncUrlInputs("", "clear"); els.ytUrlInput.focus(); });

async function pasteToUrl(targetEl) {
  try {
    const text = await navigator.clipboard.readText();
    if (text) {
      state.inspectedInfo = null;
      syncUrlInputs(text.trim(), "paste");
      targetEl.focus();
      showToast("Pasted URL from clipboard.", "info");
    }
  } catch {
    showToast("Clipboard permission denied — paste directly into the field.", "error");
  }
}
els.homeBtnPaste.addEventListener("click", () => pasteToUrl(els.homeUrlInput));
els.btnPasteUrl.addEventListener("click", () => pasteToUrl(els.ytUrlInput));

els.homeUrlForm.addEventListener("submit", (e) => { e.preventDefault(); inspectUrl(els.homeUrlInput.value, true); });
els.ytInspectForm.addEventListener("submit", (e) => { e.preventDefault(); inspectUrl(els.ytUrlInput.value, false); });

els.ytQualityChips.addEventListener("click", (e) => {
  const chip = e.target.closest("[data-quality-value]");
  if (!chip) return;
  const val = chip.dataset.qualityValue;
  els.ytQuality.value = val;
  els.ytQualityChips.querySelectorAll(".choice-chip").forEach((c) => c.classList.toggle("is-selected", c === chip));
});

els.ytModeRadios.forEach((r) => r.addEventListener("change", populateDownloadFormats));
els.ytFormat.addEventListener("change", syncDownloadControls);

els.ytDownloadForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  const url = els.ytUrlInput.value.trim();
  if (!url) { showToast("Enter a URL above first.", "error"); return; }
  const mode = els.ytModeRadios.find((r) => r.checked)?.value || "video";
  els.btnStartYt.disabled = true;
  try {
    const job = await apiFetch("/api/media/download", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        url,
        mode,
        target_format: els.ytFormat.value,
        quality: els.ytQuality.value,
        audio_bitrate: els.ytBitrate.value,
        quality_preset: els.ytPreset.value,
        start_time: els.ytStart.value.trim() || null,
        end_time: els.ytEnd.value.trim() || null,
        reencode_for_compatibility: els.ytCompatReencode.checked,
      }),
    });
    upsertJob(job);
    trackJob(job.job_id);
    showToast("Download added to queue.", "success");
    switchView("queue");
  } catch (err) {
    showToast(err.message, "error");
  } finally {
    els.btnStartYt.disabled = false;
  }
});

// Converter bindings
els.dropZone.addEventListener("click", () => els.fileUploadInput.click());
els.dropZone.addEventListener("keydown", (e) => { if (e.key === "Enter" || e.key === " ") { e.preventDefault(); els.fileUploadInput.click(); } });
els.fileUploadInput.addEventListener("change", () => { if (els.fileUploadInput.files?.[0]) { uploadMediaFile(els.fileUploadInput.files[0]); els.fileUploadInput.value = ""; } });
["dragenter", "dragover"].forEach((ev) => els.dropZone.addEventListener(ev, (e) => { e.preventDefault(); els.dropZone.classList.add("is-dragover"); }));
["dragleave", "drop"].forEach((ev) => els.dropZone.addEventListener(ev, (e) => { e.preventDefault(); els.dropZone.classList.remove("is-dragover"); }));
els.dropZone.addEventListener("drop", (e) => { const f = e.dataTransfer?.files?.[0]; if (f) uploadMediaFile(f); });
els.convSourceSelect.addEventListener("change", () => selectSourceFile(els.convSourceSelect.value));
els.convFormat.addEventListener("change", syncConverterControls);
els.convMute.addEventListener("change", syncConverterControls);

els.convertForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  if (!state.selectedFileId) { showToast("Select a source file first.", "error"); return; }
  els.btnStartConvert.disabled = true;
  try {
    const job = await apiFetch("/api/media/convert", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        source_file_id: state.selectedFileId,
        target_format: els.convFormat.value,
        quality_preset: els.convPreset.value,
        resolution: els.convResolution.value,
        audio_bitrate: els.convBitrate.value,
        start_time: els.convStart.value.trim() || null,
        end_time: els.convEnd.value.trim() || null,
        mute_audio: els.convMute.checked,
        fps: els.convFps.value ? Number(els.convFps.value) : null,
      }),
    });
    upsertJob(job);
    trackJob(job.job_id);
    showToast(`Conversion queued (${els.convFormat.value.toUpperCase()}).`, "success");
    switchView("queue");
  } catch (err) {
    showToast(err.message, "error");
  } finally {
    els.btnStartConvert.disabled = false;
  }
});

// Queue & History filters + search
document.querySelectorAll("[data-queue-filter]").forEach((btn) => {
  btn.addEventListener("click", () => {
    state.queueFilter = btn.dataset.queueFilter;
    document.querySelectorAll("[data-queue-filter]").forEach((b) => b.classList.toggle("is-active", b === btn));
    renderJobs();
  });
});
document.querySelectorAll("[data-filter]").forEach((btn) => {
  btn.addEventListener("click", () => {
    state.historyFilter = btn.dataset.filter;
    document.querySelectorAll("[data-filter]").forEach((b) => b.classList.toggle("is-active", b === btn));
    renderFiles();
  });
});
els.historySearch.addEventListener("input", () => { state.historyQuery = els.historySearch.value; renderFiles(); });

// Settings bindings
els.prefDefaultQuality.addEventListener("change", () => savePrefs({ defaultQuality: els.prefDefaultQuality.value }));
els.prefDefaultFormat.addEventListener("change", () => savePrefs({ defaultFormat: els.prefDefaultFormat.value }));
els.btnHeaderUpdate.addEventListener("click", () => checkForAppUpdates(false));
els.btnSettingsCheckUpdate.addEventListener("click", () => checkForAppUpdates(false));
els.btnInstallUpdate.addEventListener("click", startUpdateInstall);
els.btnDismissUpdate.addEventListener("click", () => els.updateBanner.classList.add("is-hidden"));

// Rename dialog
els.renameCancel.addEventListener("click", () => els.renameDialog.close());
els.renameForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  const nextName = els.renameInput.value.trim();
  if (!nextName || !state.renameFileId) return;
  try {
    await apiFetch(`/api/media/files/${encodeURIComponent(state.renameFileId)}`, {
      method: "PATCH",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ filename: nextName }),
    });
    els.renameDialog.close();
    await refreshFiles();
    showToast("File renamed.", "success");
  } catch (err) {
    showToast(err.message, "error");
  }
});

// Delegated row actions
document.addEventListener("click", async (e) => {
  const btn = e.target.closest("[data-action]");
  if (!btn) return;
  const action = btn.dataset.action;
  try {
    if (action === "cancel-job") {
      const updated = await apiFetch(`/api/jobs/${encodeURIComponent(btn.dataset.jobId)}/cancel`, { method: "POST" });
      upsertJob(updated);
      stopTrackingJob(updated.job_id);
    } else if (action === "delete-job") {
      const id = btn.dataset.jobId;
      await apiFetch(`/api/jobs/${encodeURIComponent(id)}`, { method: "DELETE" });
      state.jobs = state.jobs.filter((j) => j.job_id !== id);
      renderJobs();
    } else if (action === "convert-file") {
      switchView("converter");
      await selectSourceFile(btn.dataset.fileId);
    } else if (action === "rename-file") {
      const f = state.files.find((x) => x.file_id === btn.dataset.fileId);
      if (f) {
        state.renameFileId = f.file_id;
        els.renameInput.value = f.filename.replace(/\.[^.]+$/, "");
        els.renameDialog.showModal();
        els.renameInput.select();
      }
    } else if (action === "delete-file") {
      await apiFetch(`/api/media/files/${encodeURIComponent(btn.dataset.fileId)}`, { method: "DELETE" });
      await Promise.all([refreshFiles(), refreshStorage()]);
      showToast("File deleted.", "info");
    }
  } catch (err) {
    showToast(err.message, "error");
  }
});

// Desktop keyboard shortcuts
document.addEventListener("keydown", (e) => {
  if ((e.ctrlKey || e.metaKey) && e.key >= "1" && e.key <= "6") {
    e.preventDefault();
    const views = ["home", "downloader", "converter", "queue", "history", "settings"];
    switchView(views[Number(e.key) - 1]);
  } else if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "l") {
    e.preventDefault();
    if (state.activeView === "downloader") els.ytUrlInput.focus();
    else { switchView("home"); els.homeUrlInput.focus(); }
  } else if (e.key === "Escape" && state.activeView === "history" && els.historySearch.value) {
    els.historySearch.value = "";
    state.historyQuery = "";
    renderFiles();
  }
});

async function bootstrap() {
  applyTheme(state.prefs.theme || "dark");
  applyGlass(Boolean(state.prefs.reduceTransparency));
  if (els.prefReduceTransparency) {
    els.prefReduceTransparency.addEventListener("change", () => applyGlass(els.prefReduceTransparency.checked));
  }
  els.prefDefaultQuality.value = state.prefs.defaultQuality || "1080";
  els.prefDefaultFormat.value = state.prefs.defaultFormat || "mp4";
  renderQualityChips(["best", "2160", "1440", "1080", "720", "480", "360"], state.prefs.defaultQuality || "1080");

  try {
    const health = await apiFetch("/api/health");
    state.profiles = health.profiles || [];
    state.appVersion = health.app_version || "3.2.1";
    state.isDesktop = Boolean(health.is_desktop);

    els.statusYtDlp.textContent = health.yt_dlp_available ? `yt-dlp ${health.yt_dlp_version}` : "yt-dlp missing";
    els.statusYtDlp.classList.toggle("is-ok", Boolean(health.yt_dlp_available));
    els.statusYtDlp.classList.toggle("is-err", !health.yt_dlp_available);

    els.statusFfmpeg.textContent = health.ffmpeg_available ? "FFmpeg ready" : "FFmpeg missing";
    els.statusFfmpeg.classList.toggle("is-ok", Boolean(health.ffmpeg_available));
    els.statusFfmpeg.classList.toggle("is-err", !health.ffmpeg_available);

    els.btnHeaderUpdate.textContent = `v${state.appVersion}`;
    populateDownloadFormats();
    populateConverterFormats(null);
    await Promise.all([refreshJobs(), refreshFiles(), refreshStorage()]);
    setTimeout(() => checkForAppUpdates(true), 1600);
  } catch (err) {
    showToast(`Backend connection error: ${err.message}`, "error");
  }
}

bootstrap();
