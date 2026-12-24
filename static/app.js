// TubeForge Studio frontend client

const state = {
  appVersion: "",
  isDesktop: false,
  availableUpdate: null,
  updatePollTimer: null,
  profiles: [],
  jobs: [],
  files: [],
  activeTab: "downloader",
  libraryFilter: "all",
  selectedFileId: "",
  detectedPlatform: "youtube",
  inspectedInfo: null,
  eventSources: new Map(),
  pollTimers: new Map(),
};

const els = {
  statusYtDlp: document.getElementById("status-ytdlp"),
  statusFfmpeg: document.getElementById("status-ffmpeg"),
  btnCheckUpdate: document.getElementById("btn-check-update"),
  updateBanner: document.getElementById("update-banner"),
  updateBannerTitle: document.getElementById("update-banner-title"),
  updateBannerMeta: document.getElementById("update-banner-meta"),
  btnInstallUpdate: document.getElementById("btn-install-update"),
  linkDownloadUpdate: document.getElementById("link-download-update"),
  btnDismissUpdate: document.getElementById("btn-dismiss-update"),
  updateProgressWrap: document.getElementById("update-progress-wrap"),
  updateProgressLabel: document.getElementById("update-progress-label"),
  updateProgressPct: document.getElementById("update-progress-pct"),
  updateProgressFill: document.getElementById("update-progress-fill"),
  libraryBadge: document.getElementById("library-count-badge"),
  toastRegion: document.getElementById("toast-region"),
  tabButtons: Array.from(document.querySelectorAll('[role="tab"]')),
  tabPanels: {
    downloader: document.getElementById("panel-downloader"),
    status: document.getElementById("panel-status"),
    converter: document.getElementById("panel-converter"),
    library: document.getElementById("panel-library"),
  },
  pillIndicator: document.getElementById("pill-nav-indicator"),
  btnStatusToConverter: document.getElementById("btn-status-to-converter"),
  statFormats: document.getElementById("stat-formats"),
  statActiveJobs: document.getElementById("stat-active-jobs"),
  statLibraryFiles: document.getElementById("stat-library-files"),
  quickPlatformBtns: Array.from(document.querySelectorAll("[data-platform-quick]")),
  // YouTube & Instagram downloader
  detectedPlatformBadge: document.getElementById("detected-platform-badge"),
  ytPlatformPill: document.getElementById("yt-platform-pill"),
  ytInspectForm: document.getElementById("yt-inspect-form"),
  ytUrlInput: document.getElementById("yt-url-input"),
  btnPasteUrl: document.getElementById("btn-paste-url"),
  btnInspectUrl: document.getElementById("btn-inspect-url"),
  ytPreviewCard: document.getElementById("yt-preview-card"),
  ytThumb: document.getElementById("yt-thumb"),
  ytDurationBadge: document.getElementById("yt-duration-badge"),
  ytTitle: document.getElementById("yt-title"),
  ytUploader: document.getElementById("yt-uploader"),
  ytViews: document.getElementById("yt-views"),
  ytMaxRes: document.getElementById("yt-max-res"),
  ytDescription: document.getElementById("yt-description"),
  ytDownloadForm: document.getElementById("yt-download-form"),
  ytModeRadios: Array.from(document.querySelectorAll('input[name="yt-mode"]')),
  ytQualityGroup: document.getElementById("yt-quality-group"),
  ytQuality: document.getElementById("yt-quality"),
  ytFormat: document.getElementById("yt-format"),
  ytPresetGroup: document.getElementById("yt-preset-group"),
  ytPreset: document.getElementById("yt-preset"),
  ytBitrateGroup: document.getElementById("yt-bitrate-group"),
  ytBitrate: document.getElementById("yt-bitrate"),
  ytStart: document.getElementById("yt-start"),
  ytEnd: document.getElementById("yt-end"),
  ytCompatRow: document.getElementById("yt-compat-row"),
  ytCompatReencode: document.getElementById("yt-compat-reencode"),
  btnStartYt: document.getElementById("btn-start-yt"),
  // Converter
  dropZone: document.getElementById("drop-zone"),
  fileUploadInput: document.getElementById("file-upload-input"),
  uploadProgressWrap: document.getElementById("upload-progress-wrap"),
  uploadProgressLabel: document.getElementById("upload-progress-label"),
  uploadProgressPct: document.getElementById("upload-progress-pct"),
  uploadProgressFill: document.getElementById("upload-progress-fill"),
  convSourceSelect: document.getElementById("conv-source-select"),
  sourceProbeCard: document.getElementById("source-probe-card"),
  probeFilename: document.getElementById("probe-filename"),
  probeSize: document.getElementById("probe-size"),
  probeDuration: document.getElementById("probe-duration"),
  probeVideo: document.getElementById("probe-video"),
  probeAudio: document.getElementById("probe-audio"),
  probeBitrate: document.getElementById("probe-bitrate"),
  probeNotice: document.getElementById("probe-notice"),
  convertForm: document.getElementById("convert-form"),
  convFormat: document.getElementById("conv-format"),
  convFormatDesc: document.getElementById("conv-format-desc"),
  convResolutionGroup: document.getElementById("conv-resolution-group"),
  convResolution: document.getElementById("conv-resolution"),
  convPresetGroup: document.getElementById("conv-preset-group"),
  convPreset: document.getElementById("conv-preset"),
  convBitrateGroup: document.getElementById("conv-bitrate-group"),
  convBitrate: document.getElementById("conv-bitrate"),
  convFpsGroup: document.getElementById("conv-fps-group"),
  convFps: document.getElementById("conv-fps"),
  convStart: document.getElementById("conv-start"),
  convEnd: document.getElementById("conv-end"),
  convMuteRow: document.getElementById("conv-mute-row"),
  convMute: document.getElementById("conv-mute"),
  btnStartConvert: document.getElementById("btn-start-convert"),
  // Queue & Library
  recentJobsList: document.getElementById("recent-jobs-list"),
  allJobsList: document.getElementById("all-jobs-list"),
  libraryFilesList: document.getElementById("library-files-list"),
  filterChips: Array.from(document.querySelectorAll(".filter-chip")),
  btnViewAllJobs: document.getElementById("btn-view-all-jobs"),
  liveActivitySection: document.getElementById("live-activity-section"),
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
  const units = ["KB", "MB", "GB"];
  let val = bytes / 1024;
  let idx = 0;
  while (val >= 1024 && idx < units.length - 1) {
    val /= 1024;
    idx += 1;
  }
  return `${val.toFixed(val >= 100 ? 0 : 1)} ${units[idx]}`;
}

function showToast(message, type = "info") {
  const toast = document.createElement("div");
  toast.className = `toast toast--${type}`;
  toast.innerHTML = `<span>${escapeHtml(message)}</span>`;
  const closeBtn = document.createElement("button");
  closeBtn.type = "button";
  closeBtn.className = "btn btn--ghost btn--sm";
  closeBtn.textContent = "Dismiss";
  closeBtn.addEventListener("click", () => toast.remove());
  toast.appendChild(closeBtn);
  els.toastRegion.prepend(toast);
  setTimeout(() => toast.remove(), 7000);
}

async function apiFetch(url, options = {}) {
  const response = await fetch(url, options);
  const contentType = response.headers.get("content-type") || "";
  const data = contentType.includes("application/json") ? await response.json() : await response.text();
  if (!response.ok) {
    const detail = typeof data === "object" && data?.detail ? data.detail : String(data || response.statusText);
    throw new Error(detail);
  }
  return data;
}

function movePillIndicator(tabName) {
  const activeBtn = els.tabButtons.find((b) => b.dataset.tab === tabName);
  if (!activeBtn || !els.pillIndicator) return;
  const x = activeBtn.offsetLeft - 6;
  const w = activeBtn.offsetWidth;
  els.pillIndicator.style.width = `${w}px`;
  els.pillIndicator.style.transform = `translate3d(${x}px, 0, 0)`;
}

function switchTab(tabName) {
  state.activeTab = tabName;
  els.tabButtons.forEach((btn) => {
    const active = btn.dataset.tab === tabName;
    btn.classList.toggle("is-active", active);
    btn.setAttribute("aria-selected", active ? "true" : "false");
    btn.tabIndex = active ? 0 : -1;
  });

  Object.entries(els.tabPanels).forEach(([key, panel]) => {
    const active = key === tabName;
    panel.classList.toggle("is-active", active);
    panel.hidden = !active;
  });

  els.liveActivitySection.classList.toggle("is-hidden", tabName === "library" || tabName === "status");
  requestAnimationFrame(() => movePillIndicator(tabName));
}

const NON_CONVERTIBLE_EXTS = new Set(["zip", "jpg", "jpeg", "png", "webp"]);

function detectUrlPlatform(rawUrl) {
  try {
    const parsed = new URL(rawUrl.trim());
    const host = parsed.hostname.toLowerCase();
    if (
      host === "instagram.com" ||
      host.endsWith(".instagram.com") ||
      host === "instagr.am" ||
      host.endsWith(".instagr.am")
    ) {
      return "instagram";
    }
    if (
      host === "facebook.com" ||
      host.endsWith(".facebook.com") ||
      host === "fb.watch" ||
      host.endsWith(".fb.watch")
    ) {
      return "facebook";
    }
    if (
      host === "youtube.com" ||
      host.endsWith(".youtube.com") ||
      host === "youtu.be" ||
      host.endsWith(".youtu.be") ||
      host.endsWith("youtube-nocookie.com")
    ) {
      return "youtube";
    }
  } catch {
    // Ignore incomplete URLs while typing
  }
  return null;
}

function updateDetectedPlatformBadge(rawUrl) {
  const platform = detectUrlPlatform(rawUrl);
  if (!platform) {
    els.detectedPlatformBadge.classList.add("is-hidden");
    return;
  }
  state.detectedPlatform = platform;
  els.detectedPlatformBadge.classList.remove("is-hidden", "platform-pill--yt", "platform-pill--ig", "platform-pill--fb");
  if (platform === "instagram") {
    els.detectedPlatformBadge.textContent = "Instagram Detected";
    els.detectedPlatformBadge.classList.add("platform-pill--ig");
  } else if (platform === "facebook") {
    els.detectedPlatformBadge.textContent = "Facebook Detected";
    els.detectedPlatformBadge.classList.add("platform-pill--fb");
  } else {
    els.detectedPlatformBadge.textContent = "YouTube Detected";
    els.detectedPlatformBadge.classList.add("platform-pill--yt");
  }
  populateYouTubeFormats();
}

function populateYouTubeFormats() {
  const mode = els.ytModeRadios.find((r) => r.checked)?.value || "video";
  const matching = state.profiles.filter((p) => (mode === "audio" ? p.kind === "audio" : p.kind !== "audio"));
  const activePlatform = state.inspectedInfo?.platform || state.detectedPlatform;
  const isMeta = activePlatform === "instagram" || activePlatform === "facebook";
  const isImageOrCarousel =
    isMeta && (state.inspectedInfo?.media_type === "image" || state.inspectedInfo?.media_type === "carousel");

  const previous = els.ytFormat.value;
  let optionsHtml = "";
  if (isMeta && mode === "video") {
    optionsHtml += `<option value="original">Original (Keep Native Photo / Video / ZIP)</option>`;
  }
  optionsHtml += matching
    .map((p) => `<option value="${escapeHtml(p.key)}">${escapeHtml(p.label)}</option>`)
    .join("");
  els.ytFormat.innerHTML = optionsHtml;

  if (isImageOrCarousel && mode === "video") {
    els.ytFormat.value = "original";
  } else if (els.ytFormat.querySelector(`option[value="${previous}"]`)) {
    els.ytFormat.value = previous;
  } else {
    els.ytFormat.value = mode === "audio" ? "mp3" : isMeta ? "original" : "mp4";
  }

  els.ytQualityGroup.classList.toggle("is-hidden", mode === "audio" || isImageOrCarousel);
  els.ytCompatRow.classList.toggle("is-hidden", mode === "audio" || isImageOrCarousel || els.ytFormat.value === "original");
  syncYouTubeFormatControls();
}

function syncYouTubeFormatControls() {
  const isOriginal = els.ytFormat.value === "original";
  const profile = state.profiles.find((p) => p.key === els.ytFormat.value);
  const mode = els.ytModeRadios.find((r) => r.checked)?.value || "video";
  const isImageOrCarousel =
    (state.inspectedInfo?.platform === "instagram" || state.inspectedInfo?.platform === "facebook") &&
    (state.inspectedInfo?.media_type === "image" || state.inspectedInfo?.media_type === "carousel");
  const showBitrate = !isOriginal && Boolean(profile?.supports_audio_bitrate);
  els.ytBitrateGroup.classList.toggle("is-hidden", !showBitrate);
  els.ytPresetGroup.classList.toggle("is-hidden", isOriginal || mode === "audio" || els.ytFormat.value === "gif");
  els.ytCompatRow.classList.toggle("is-hidden", isOriginal || mode === "audio" || isImageOrCarousel);
}

function populateConverterFormats(probe = null) {
  const audioOnlySource = Boolean(probe && !probe.video_codec);
  const noAudioSource = Boolean(probe && !probe.audio_codec);

  const previous = els.convFormat.value;
  const groups = [
    { label: "Video Formats", items: state.profiles.filter((p) => p.kind === "video") },
    { label: "Animation", items: state.profiles.filter((p) => p.kind === "animation") },
    { label: "Audio Extraction / Formats", items: state.profiles.filter((p) => p.kind === "audio") },
  ];

  els.convFormat.innerHTML = groups
    .map((g) => {
      const options = g.items
        .map((p) => {
          const disabled = (audioOnlySource && p.kind !== "audio") || (noAudioSource && p.kind === "audio");
          return `<option value="${escapeHtml(p.key)}" ${disabled ? "disabled" : ""}>${escapeHtml(p.label)}</option>`;
        })
        .join("");
      return `<optgroup label="${escapeHtml(g.label)}">${options}</optgroup>`;
    })
    .join("");

  const enabledOptions = Array.from(els.convFormat.options).filter((o) => !o.disabled);
  if (enabledOptions.some((o) => o.value === previous)) {
    els.convFormat.value = previous;
  } else if (enabledOptions.length > 0) {
    els.convFormat.value = audioOnlySource ? "mp3" : enabledOptions[0].value;
  }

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

function renderJobCard(job) {
  const isTerminal = ["completed", "failed", "cancelled"].includes(job.status);
  const badgeClass =
    job.status === "completed"
      ? "badge--completed"
      : job.status === "failed"
        ? "badge--failed"
        : job.status === "cancelled"
          ? "badge--cancelled"
          : "badge--active";

  const fillClass =
    job.status === "completed"
      ? "progress-fill--done"
      : job.status === "failed"
        ? "progress-fill--error"
        : "";

  const metaParts = [job.stage_label];
  if (job.speed) metaParts.push(job.speed);
  if (job.eta) metaParts.push(`ETA ${job.eta}`);
  if (job.status === "completed" && job.output_size_bytes != null) {
    if (job.source_size_bytes) {
      const pctDiff = Math.round(((job.output_size_bytes - job.source_size_bytes) / job.source_size_bytes) * 100);
      const sign = pctDiff > 0 ? "+" : "";
      metaParts.push(`${formatBytes(job.source_size_bytes)} -> ${formatBytes(job.output_size_bytes)} (${sign}${pctDiff}%)`);
    } else {
      metaParts.push(formatBytes(job.output_size_bytes));
    }
  }
  if (job.error) metaParts.push(job.error);

  const thumbHtml = job.thumbnail
    ? `<img class="job-thumb" src="${escapeHtml(job.thumbnail)}" alt="">`
    : "";

  let actionsHtml = "";
  if (!isTerminal) {
    actionsHtml = `<button class="btn btn--danger btn--sm" type="button" data-action="cancel-job" data-job-id="${escapeHtml(job.job_id)}">Cancel</button>`;
  } else {
    if (job.status === "completed" && job.output_file_id) {
      actionsHtml += `<a class="btn btn--secondary btn--sm" href="/api/media/files/${encodeURIComponent(job.output_file_id)}/download">Save File</a>`;
      const outExt = String(job.output_filename || "").split(".").pop().toLowerCase();
      if (!NON_CONVERTIBLE_EXTS.has(outExt)) {
        actionsHtml += `<button class="btn btn--ghost btn--sm" type="button" data-action="convert-file" data-file-id="${escapeHtml(job.output_file_id)}">Convert</button>`;
      }
    }
    actionsHtml += `<button class="btn btn--ghost btn--sm" type="button" data-action="delete-job" data-job-id="${escapeHtml(job.job_id)}">Dismiss</button>`;
  }

  return `
    <article class="job-item" data-job-id="${escapeHtml(job.job_id)}">
      <div class="job-top">
        <div class="job-title-wrap">
          ${thumbHtml}
          <div style="min-width:0">
            <p class="job-title">${escapeHtml(job.title)}</p>
            <p class="job-sub">${escapeHtml(metaParts.join(" · "))}</p>
          </div>
        </div>
        <div class="job-actions">
          <span class="badge ${badgeClass}">${escapeHtml(job.status)}</span>
          ${actionsHtml}
        </div>
      </div>
      <div>
        <div class="progress-row">
          <span>${escapeHtml(job.target_format.toUpperCase())}</span>
          <span>${Math.round(job.progress || 0)}%</span>
        </div>
        <div class="progress-track" role="progressbar" aria-valuemin="0" aria-valuemax="100" aria-valuenow="${Math.round(job.progress || 0)}">
          <div class="progress-fill ${fillClass}" style="width: ${Math.min(100, Math.max(0, job.progress || 0))}%"></div>
        </div>
      </div>
    </article>
  `;
}

function renderJobs() {
  if (state.jobs.length === 0) {
    const empty = `<div class="empty-state">No download or conversion jobs yet. Start one above to monitor live progress.</div>`;
    els.recentJobsList.innerHTML = empty;
    els.allJobsList.innerHTML = empty;
  } else {
    els.recentJobsList.innerHTML = state.jobs.slice(0, 4).map(renderJobCard).join("");
    els.allJobsList.innerHTML = state.jobs.map(renderJobCard).join("");
  }

  const activeCount = state.jobs.filter((j) => !["completed", "failed", "cancelled"].includes(j.status)).length;
  els.libraryBadge.textContent = String(activeCount > 0 ? activeCount : state.files.length);
  if (els.statActiveJobs) els.statActiveJobs.textContent = String(activeCount);
  if (els.statLibraryFiles) els.statLibraryFiles.textContent = String(state.files.length);
}

function renderFiles() {
  // Update converter source dropdown (only convertible video/audio files)
  const convertibleFiles = state.files.filter((f) => !NON_CONVERTIBLE_EXTS.has(String(f.ext || "").toLowerCase()));
  const prevSelected = state.selectedFileId || els.convSourceSelect.value;
  els.convSourceSelect.innerHTML =
    `<option value="">-- Select an uploaded or downloaded file --</option>` +
    convertibleFiles
      .map(
        (f) =>
          `<option value="${escapeHtml(f.file_id)}">[${escapeHtml(f.source.toUpperCase())}] ${escapeHtml(f.filename)} (${escapeHtml(formatBytes(f.size_bytes))})</option>`
      )
      .join("");
  if (convertibleFiles.some((f) => f.file_id === prevSelected)) {
    els.convSourceSelect.value = prevSelected;
  } else if (state.selectedFileId) {
    state.selectedFileId = "";
    els.sourceProbeCard.classList.add("is-hidden");
    els.btnStartConvert.disabled = true;
  }

  const filtered =
    state.libraryFilter === "all"
      ? state.files
      : state.files.filter((f) => f.source === state.libraryFilter);

  if (filtered.length === 0) {
    els.libraryFilesList.innerHTML = `<div class="empty-state">No saved media files match this filter.</div>`;
  } else {
    els.libraryFilesList.innerHTML = filtered
      .map((f) => {
        const probeSummary = [];
        if (f.probe?.duration_string) probeSummary.push(f.probe.duration_string);
        if (f.probe?.width && f.probe?.height) probeSummary.push(`${f.probe.width}x${f.probe.height}`);
        if (f.probe?.video_codec) probeSummary.push(f.probe.video_codec);
        if (f.probe?.audio_codec) probeSummary.push(f.probe.audio_codec);
        probeSummary.push(formatBytes(f.size_bytes));
        return `
          <article class="file-item">
            <div class="file-top">
              <div style="min-width:0; flex: 1 1 260px">
                <p class="job-title">${escapeHtml(f.filename)}</p>
                <p class="job-sub">${escapeHtml(f.source.toUpperCase())} · ${escapeHtml(probeSummary.join(" · "))}</p>
              </div>
              <div class="file-actions">
                <a class="btn btn--secondary btn--sm" href="/api/media/files/${encodeURIComponent(f.file_id)}/download">Download</a>
                ${NON_CONVERTIBLE_EXTS.has(String(f.ext || "").toLowerCase()) ? "" : `<button class="btn btn--ghost btn--sm" type="button" data-action="convert-file" data-file-id="${escapeHtml(f.file_id)}">Convert</button>`}
                <button class="btn btn--danger btn--sm" type="button" data-action="delete-file" data-file-id="${escapeHtml(f.file_id)}">Delete</button>
              </div>
            </div>
          </article>
        `;
      })
      .join("");
  }

  const activeCount = state.jobs.filter((j) => !["completed", "failed", "cancelled"].includes(j.status)).length;
  els.libraryBadge.textContent = String(activeCount > 0 ? activeCount : state.files.length);
  if (els.statActiveJobs) els.statActiveJobs.textContent = String(activeCount);
  if (els.statLibraryFiles) els.statLibraryFiles.textContent = String(state.files.length);
}

function upsertJob(job) {
  const idx = state.jobs.findIndex((j) => j.job_id === job.job_id);
  if (idx >= 0) {
    state.jobs[idx] = job;
  } else {
    state.jobs.unshift(job);
  }
  renderJobs();
}

function stopTrackingJob(jobId) {
  const es = state.eventSources.get(jobId);
  if (es) {
    es.close();
    state.eventSources.delete(jobId);
  }
  const timer = state.pollTimers.get(jobId);
  if (timer) {
    clearInterval(timer);
    state.pollTimers.delete(jobId);
  }
}

function trackJob(jobId) {
  if (state.eventSources.has(jobId)) return;

  const es = new EventSource(`/api/jobs/${encodeURIComponent(jobId)}/events`);
  state.eventSources.set(jobId, es);

  es.onmessage = async (event) => {
    try {
      const updated = JSON.parse(event.data);
      upsertJob(updated);
      if (["completed", "failed", "cancelled"].includes(updated.status)) {
        stopTrackingJob(jobId);
        await refreshFiles();
        if (updated.status === "completed") {
          showToast(`Finished: ${updated.output_filename || updated.title}`, "success");
        } else if (updated.status === "failed") {
          showToast(`Job failed: ${updated.error || "Unknown error"}`, "error");
        }
      }
    } catch {
      // Ignore malformed SSE payloads
    }
  };

  es.onerror = () => {
    es.close();
    state.eventSources.delete(jobId);
    if (!state.pollTimers.has(jobId)) {
      const timer = setInterval(async () => {
        try {
          const job = await apiFetch(`/api/jobs/${encodeURIComponent(jobId)}`);
          upsertJob(job);
          if (["completed", "failed", "cancelled"].includes(job.status)) {
            stopTrackingJob(jobId);
            await refreshFiles();
          }
        } catch {
          stopTrackingJob(jobId);
        }
      }, 1500);
      state.pollTimers.set(jobId, timer);
    }
  };
}

async function refreshJobs() {
  state.jobs = await apiFetch("/api/jobs");
  renderJobs();
  state.jobs
    .filter((j) => !["completed", "failed", "cancelled"].includes(j.status))
    .forEach((j) => trackJob(j.job_id));
}

async function refreshFiles() {
  state.files = await apiFetch("/api/media/files");
  renderFiles();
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
    els.probeDuration.textContent = probe.duration_string || "Unknown";
    els.probeVideo.textContent = probe.video_codec
      ? `${probe.video_codec}${probe.width && probe.height ? ` (${probe.width}x${probe.height})` : ""}${probe.fps ? ` @ ${probe.fps}fps` : ""}`
      : "None (Audio only)";
    els.probeAudio.textContent = probe.audio_codec
      ? `${probe.audio_codec}${probe.sample_rate ? ` · ${probe.sample_rate} Hz` : ""}${probe.channels ? ` · ${probe.channels}` : ""}`
      : "None (Silent video)";
    els.probeBitrate.textContent = probe.bitrate_kbps ? `${probe.bitrate_kbps} kb/s` : "Variable";

    if (!probe.video_codec) {
      els.probeNotice.textContent = "Audio-only source detected: video output formats are disabled.";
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
  const formData = new FormData();
  formData.append("file", file);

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
      if (pct === 100) {
        els.uploadProgressLabel.textContent = "Probing media streams...";
      }
    }
  };

  xhr.onload = async () => {
    els.uploadProgressWrap.classList.add("is-hidden");
    try {
      const data = JSON.parse(xhr.responseText || "{}");
      if (xhr.status >= 200 && xhr.status < 300) {
        showToast(`Uploaded ${data.filename}`, "success");
        await refreshFiles();
        await selectSourceFile(data.file_id);
      } else {
        showToast(data.detail || "Upload failed.", "error");
      }
    } catch {
      showToast("Upload failed with unexpected server response.", "error");
    }
  };

  xhr.onerror = () => {
    els.uploadProgressWrap.classList.add("is-hidden");
    showToast("Network error while uploading file.", "error");
  };

  xhr.send(formData);
}

// Event bindings
els.tabButtons.forEach((btn, idx) => {
  btn.addEventListener("click", () => switchTab(btn.dataset.tab));
  btn.addEventListener("keydown", (e) => {
    if (e.key === "ArrowRight") {
      const next = els.tabButtons[(idx + 1) % els.tabButtons.length];
      next.focus();
      switchTab(next.dataset.tab);
    } else if (e.key === "ArrowLeft") {
      const prev = els.tabButtons[(idx - 1 + els.tabButtons.length) % els.tabButtons.length];
      prev.focus();
      switchTab(prev.dataset.tab);
    }
  });
});

els.btnViewAllJobs.addEventListener("click", () => switchTab("library"));
els.btnStatusToConverter?.addEventListener("click", () => switchTab("converter"));
window.addEventListener("resize", () => movePillIndicator(state.activeTab));

els.quickPlatformBtns.forEach((btn) => {
  btn.addEventListener("click", () => {
    const plat = btn.dataset.platformQuick;
    if (plat === "whatsapp") {
      switchTab("status");
      return;
    }
    const placeholders = {
      youtube: "Paste YouTube URL (https://youtube.com/watch?v=... or shorts/...)",
      instagram: "Paste public Instagram link (/p/..., /reel/..., /tv/...)",
      facebook: "Paste public Facebook link (fb.watch/..., /reel/..., /posts/..., /stories/...)",
    };
    if (placeholders[plat]) {
      els.ytUrlInput.placeholder = placeholders[plat];
    }
    els.ytUrlInput.focus();
  });
});

els.ytUrlInput.addEventListener("input", () => {
  state.inspectedInfo = null;
  updateDetectedPlatformBadge(els.ytUrlInput.value);
});

els.btnPasteUrl.addEventListener("click", async () => {
  try {
    const clip = await navigator.clipboard.readText();
    if (clip) {
      els.ytUrlInput.value = clip.trim();
      state.inspectedInfo = null;
      updateDetectedPlatformBadge(els.ytUrlInput.value);
      els.ytUrlInput.focus();
    }
  } catch {
    showToast("Clipboard permission denied — paste directly into the URL box.", "error");
  }
});

els.ytInspectForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  const url = els.ytUrlInput.value.trim();
  if (!url) {
    showToast("Please paste a YouTube, Instagram, or Facebook URL first.", "error");
    return;
  }

  els.btnInspectUrl.disabled = true;
  els.btnInspectUrl.textContent = "Inspecting...";
  try {
    const info = await apiFetch("/api/media/inspect", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ url }),
    });

    state.inspectedInfo = info;
    state.detectedPlatform = info.platform || "youtube";
    updateDetectedPlatformBadge(url);

    els.ytThumb.src = info.thumbnail || "";
    els.ytThumb.alt = `Preview for ${info.title}`;
    if (info.media_type === "carousel") {
      els.ytDurationBadge.textContent = `${info.item_count} slides`;
    } else if (info.media_type === "image") {
      els.ytDurationBadge.textContent = "Photo";
    } else {
      els.ytDurationBadge.textContent = info.duration_string || "Video";
    }
    els.ytTitle.textContent = info.title;
    const platLabel =
      info.platform === "instagram" ? "Instagram" : info.platform === "facebook" ? "Facebook" : "YouTube";
    const platClass =
      info.platform === "instagram"
        ? "platform-pill--ig"
        : info.platform === "facebook"
          ? "platform-pill--fb"
          : "platform-pill--yt";
    els.ytPlatformPill.textContent = platLabel;
    els.ytPlatformPill.classList.remove("is-hidden", "platform-pill--yt", "platform-pill--ig", "platform-pill--fb");
    els.ytPlatformPill.classList.add(platClass);

    els.ytUploader.textContent =
      info.uploader ||
      (info.platform === "instagram"
        ? "Instagram Creator"
        : info.platform === "facebook"
          ? "Facebook Page / Creator"
          : "Unknown channel");
    els.ytViews.textContent =
      info.view_count != null ? `${Number(info.view_count).toLocaleString()} views/likes` : info.media_type === "carousel" ? `${info.item_count} items (ZIP)` : "Public post";

    const highest = info.quality_choices.find((q) => q !== "best");
    if (info.media_type === "carousel") {
      els.ytMaxRes.textContent = `${info.item_count} Slides · Carousel`;
    } else if (info.media_type === "image") {
      els.ytMaxRes.textContent = "Image Post";
    } else {
      els.ytMaxRes.textContent = highest ? `Up to ${highest}p` : "Stream Ready";
    }
    els.ytDescription.textContent = info.description || "";

    // Update quality dropdown options to match inspected stream tiers
    const labels = {
      best: "Best Available",
      "2160": "2160p (4K UHD)",
      "1440": "1440p (2K QHD)",
      "1080": "1080p (Full HD)",
      "720": "720p (HD)",
      "480": "480p (SD)",
      "360": "360p",
    };
    const prevQ = els.ytQuality.value;
    els.ytQuality.innerHTML = info.quality_choices
      .map((q) => `<option value="${escapeHtml(q)}">${escapeHtml(labels[q] || `${q}p`)}</option>`)
      .join("");
    if (info.quality_choices.includes(prevQ)) {
      els.ytQuality.value = prevQ;
    } else if (info.quality_choices.includes("1080")) {
      els.ytQuality.value = "1080";
    }

    populateYouTubeFormats();
    els.ytPreviewCard.classList.remove("is-hidden");
  } catch (err) {
    showToast(err.message, "error");
  } finally {
    els.btnInspectUrl.disabled = false;
    els.btnInspectUrl.textContent = "Inspect Link";
  }
});

els.ytModeRadios.forEach((r) => r.addEventListener("change", populateYouTubeFormats));
els.ytFormat.addEventListener("change", syncYouTubeFormatControls);

els.ytDownloadForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  const url = els.ytUrlInput.value.trim();
  if (!url) {
    showToast("Please enter a YouTube, Instagram, or Facebook URL above before downloading.", "error");
    els.ytUrlInput.focus();
    return;
  }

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
    const label =
      job.kind === "instagram_download"
        ? "Instagram"
        : job.kind === "facebook_download"
          ? "Facebook"
          : "YouTube";
    showToast(`${label} download queued.`, "success");
  } catch (err) {
    showToast(err.message, "error");
  } finally {
    els.btnStartYt.disabled = false;
  }
});

// Upload & Converter handlers
els.dropZone.addEventListener("click", () => els.fileUploadInput.click());
els.dropZone.addEventListener("keydown", (e) => {
  if (e.key === "Enter" || e.key === " ") {
    e.preventDefault();
    els.fileUploadInput.click();
  }
});
els.fileUploadInput.addEventListener("change", () => {
  if (els.fileUploadInput.files?.[0]) {
    uploadMediaFile(els.fileUploadInput.files[0]);
    els.fileUploadInput.value = "";
  }
});

["dragenter", "dragover"].forEach((evt) => {
  els.dropZone.addEventListener(evt, (e) => {
    e.preventDefault();
    els.dropZone.classList.add("is-dragover");
  });
});
["dragleave", "drop"].forEach((evt) => {
  els.dropZone.addEventListener(evt, (e) => {
    e.preventDefault();
    els.dropZone.classList.remove("is-dragover");
  });
});
els.dropZone.addEventListener("drop", (e) => {
  const file = e.dataTransfer?.files?.[0];
  if (file) uploadMediaFile(file);
});

els.convSourceSelect.addEventListener("change", () => selectSourceFile(els.convSourceSelect.value));
els.convFormat.addEventListener("change", syncConverterControls);
els.convMute.addEventListener("change", syncConverterControls);

els.convertForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  if (!state.selectedFileId) {
    showToast("Please upload or choose a source file first.", "error");
    return;
  }

  els.btnStartConvert.disabled = true;
  try {
    const fpsVal = els.convFps.value ? Number(els.convFps.value) : null;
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
        fps: fpsVal,
      }),
    });
    upsertJob(job);
    trackJob(job.job_id);
    showToast(`Conversion queued (${els.convFormat.value.toUpperCase()}).`, "success");
  } catch (err) {
    showToast(err.message, "error");
  } finally {
    els.btnStartConvert.disabled = false;
  }
});

els.filterChips.forEach((chip) => {
  chip.addEventListener("click", () => {
    state.libraryFilter = chip.dataset.filter;
    els.filterChips.forEach((c) => c.classList.toggle("is-active", c === chip));
    renderFiles();
  });
});

// Delegated job and file actions
document.addEventListener("click", async (e) => {
  const btn = e.target.closest("[data-action]");
  if (!btn) return;
  const action = btn.dataset.action;

  try {
    if (action === "cancel-job") {
      const updated = await apiFetch(`/api/jobs/${encodeURIComponent(btn.dataset.jobId)}/cancel`, {
        method: "POST",
      });
      upsertJob(updated);
      stopTrackingJob(updated.job_id);
    } else if (action === "delete-job") {
      const id = btn.dataset.jobId;
      await apiFetch(`/api/jobs/${encodeURIComponent(id)}`, { method: "DELETE" });
      state.jobs = state.jobs.filter((j) => j.job_id !== id);
      renderJobs();
    } else if (action === "convert-file") {
      switchTab("converter");
      await selectSourceFile(btn.dataset.fileId);
    } else if (action === "delete-file") {
      const id = btn.dataset.fileId;
      await apiFetch(`/api/media/files/${encodeURIComponent(id)}`, { method: "DELETE" });
      await refreshFiles();
      showToast("File deleted from library.", "info");
    }
  } catch (err) {
    showToast(err.message, "error");
  }
});

function renderUpdateBanner(info) {
  if (!info || !info.update_available) {
    els.updateBanner.classList.add("is-hidden");
    return;
  }
  state.availableUpdate = info;
  els.updateBannerTitle.textContent = `Update available: v${info.latest_version}`;
  const parts = [`Current: v${info.current_version}`];
  if (info.asset_size_bytes) parts.push(`Installer: ${formatBytes(info.asset_size_bytes)}`);
  if (info.release_name && info.release_name !== `v${info.latest_version}`) parts.push(info.release_name);
  els.updateBannerMeta.textContent = parts.join(" · ");

  els.btnInstallUpdate.classList.toggle("is-hidden", !info.can_auto_install);
  els.linkDownloadUpdate.href = info.release_url || "#";
  els.linkDownloadUpdate.classList.toggle("is-hidden", info.can_auto_install);
  els.updateBanner.classList.remove("is-hidden");

  els.btnCheckUpdate.textContent = `Update v${info.latest_version}`;
  els.btnCheckUpdate.classList.add("status-pill--update-ready");
}

async function checkForAppUpdates(silent = false) {
  const prevText = els.btnCheckUpdate.textContent;
  els.btnCheckUpdate.disabled = true;
  if (!silent) els.btnCheckUpdate.textContent = "Checking...";
  try {
    const info = await apiFetch("/api/update/check");
    if (info.update_available) {
      renderUpdateBanner(info);
      if (!silent) {
        showToast(`TubeForge Studio v${info.latest_version} is available!`, "success");
      }
    } else {
      els.btnCheckUpdate.textContent = state.appVersion ? `v${state.appVersion} · Check Updates` : "Check Updates";
      els.btnCheckUpdate.classList.remove("status-pill--update-ready");
      if (!silent) {
        showToast(`You're on the latest version (v${info.current_version}).`, "info");
      }
    }
  } catch (err) {
    els.btnCheckUpdate.textContent = prevText || (state.appVersion ? `v${state.appVersion} · Check Updates` : "Check Updates");
    if (!silent) {
      showToast(`Update check failed: ${err.message}`, "error");
    }
  } finally {
    els.btnCheckUpdate.disabled = false;
  }
}

function stopUpdatePolling() {
  if (state.updatePollTimer) {
    clearInterval(state.updatePollTimer);
    state.updatePollTimer = null;
  }
}

async function startInAppUpdateInstall() {
  els.btnInstallUpdate.disabled = true;
  els.btnDismissUpdate.classList.add("is-hidden");
  els.updateProgressWrap.classList.remove("is-hidden");
  els.updateProgressLabel.textContent = "Preparing update download...";
  els.updateProgressPct.textContent = "0%";
  els.updateProgressFill.style.width = "0%";
  els.updateProgressFill.classList.remove("progress-fill--done", "progress-fill--error");

  try {
    await apiFetch("/api/update/install", { method: "POST" });
    stopUpdatePolling();
    state.updatePollTimer = setInterval(async () => {
      try {
        const st = await apiFetch("/api/update/status");
        const pct = Math.max(0, Math.min(100, Number(st.progress || 0)));
        els.updateProgressLabel.textContent = st.message || "Updating...";
        els.updateProgressPct.textContent = `${Math.round(pct)}%`;
        els.updateProgressFill.style.width = `${pct}%`;

        if (st.status === "launching") {
          stopUpdatePolling();
          els.updateProgressFill.classList.add("progress-fill--done");
          showToast("Installer launched — TubeForge Studio will restart automatically.", "success");
        } else if (st.status === "error") {
          stopUpdatePolling();
          els.updateProgressFill.classList.add("progress-fill--error");
          els.btnInstallUpdate.disabled = false;
          els.btnDismissUpdate.classList.remove("is-hidden");
          showToast(`Update failed: ${st.error || "Unknown error"}`, "error");
        }
      } catch {
        // App may have exited cleanly as the installer restarts it
        stopUpdatePolling();
      }
    }, 350);
  } catch (err) {
    els.updateProgressWrap.classList.add("is-hidden");
    els.btnInstallUpdate.disabled = false;
    els.btnDismissUpdate.classList.remove("is-hidden");
    showToast(`Could not start update: ${err.message}`, "error");
  }
}

els.btnCheckUpdate.addEventListener("click", () => checkForAppUpdates(false));
els.btnInstallUpdate.addEventListener("click", startInAppUpdateInstall);
els.btnDismissUpdate.addEventListener("click", () => els.updateBanner.classList.add("is-hidden"));

async function bootstrap() {
  try {
    const health = await apiFetch("/api/health");
    state.profiles = health.profiles || [];
    if (els.statFormats) els.statFormats.textContent = String(state.profiles.length || 13);
    state.appVersion = health.app_version || "";
    state.isDesktop = Boolean(health.is_desktop);

    els.statusYtDlp.textContent = health.yt_dlp_available
      ? `yt-dlp: ${health.yt_dlp_version}`
      : "yt-dlp: missing";
    els.statusYtDlp.className = `status-pill ${health.yt_dlp_available ? "status-pill--ok" : "status-pill--warn"}`;

    els.statusFfmpeg.textContent = health.ffmpeg_available ? "FFmpeg: ready" : "FFmpeg: missing";
    els.statusFfmpeg.className = `status-pill ${health.ffmpeg_available ? "status-pill--ok" : "status-pill--warn"}`;

    els.btnCheckUpdate.textContent = state.appVersion ? `v${state.appVersion} · Check Updates` : "Check Updates";

    populateYouTubeFormats();
    populateConverterFormats(null);
    requestAnimationFrame(() => movePillIndicator(state.activeTab));
    await Promise.all([refreshJobs(), refreshFiles()]);
    setTimeout(() => checkForAppUpdates(true), 1800);
  } catch (err) {
    showToast(`Failed to connect to studio backend: ${err.message}`, "error");
  }
}

bootstrap();
