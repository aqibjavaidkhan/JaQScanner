<script lang="ts">
  import { onMount } from 'svelte';
  import CameraModal from './components/CameraModal.svelte';
  import CropEditor from './components/CropEditor.svelte';
  import EnhanceEditor from './components/EnhanceEditor.svelte';
  import DocViewer from './components/DocViewer.svelte';
  import {
    createBackupBlob,
    deleteDoc,
    deleteFolder,
    estimateDocSize,
    formatRelativeDate,
    loadAllData,
    restoreFromBackupFile,
    saveDoc,
    saveFolder,
    saveSettings,
    uid,
  } from './lib/db';
  import { buildPdfBlob, sanitizeFileName, shareOrDownloadBlob } from './lib/pdf';
  import { detectEdges, fileToDataUrl, qualityToMaxDim, warmUpWasm, warpDocument } from './lib/scanner';
  import {
    APP_VERSION,
    DEFAULT_SETTINGS,
    FILTERS,
    RELEASES_API_URL,
    RELEASES_URL,
    REPO_URL,
    type AppSettings,
    type FilterId,
    type Folder,
    type PageSizeMode,
    type PdfQualityMode,
    type Quad,
    type ScanDoc,
    type ScanPage,
    type ThemeMode,
  } from './lib/types';

  type Tab = 'home' | 'files' | 'tools' | 'settings';

  let tab = $state<Tab>('home');
  let docs = $state<ScanDoc[]>([]);
  let folders = $state<Folder[]>([]);
  let settings = $state<AppSettings>({ ...DEFAULT_SETTINGS });
  let wasmReady = $state(false);
  let loading = $state(true);

  let searchQuery = $state('');
  let activeFolder = $state<string | null>(null);
  let gridView = $state(false);

  // Overlays & modals
  let showCamera = $state(false);
  let cropData = $state<{ url: string; quad: Quad } | null>(null);
  let enhanceData = $state<{ originalUrl: string; warpedUrl: string; quad: Quad; filter: FilterId } | null>(null);
  let pendingDocId = $state<string | null>(null);
  let activeDocId = $state<string | null>(null);
  let toastMsg = $state('');
  let toastTimer: any;

  let showNewFolder = $state(false);
  let newFolderName = $state('');
  let showMerge = $state(false);
  let mergeIds = $state<string[]>([]);
  let showInstallHelp = $state(false);
  let isStandalone = $state(false);
  let isIos = $state(false);
  let isIosSafari = $state(false);
  let deferredInstallPrompt = $state<any>(null);
  let showUpdateModal = $state(false);
  let updateStatus = $state<{ loading: boolean; title: string; body: string; url?: string }>({
    loading: false,
    title: '',
    body: '',
  });
  let processingLabel = $state('');

  let fileInputEl: HTMLInputElement | undefined = $state();
  let backupInputEl: HTMLInputElement | undefined = $state();
  let forcedFilter = $state<FilterId | null>(null);

  const INSTALL_DONE_KEY = 'jaq_install_done';
  const INSTALL_SNOOZE_KEY = 'jaq_install_snooze';
  const SNOOZE_MS = 24 * 60 * 60 * 1000;

  function detectInstallState() {
    const ua = navigator.userAgent || '';
    const ios =
      /iPad|iPhone|iPod/.test(ua) ||
      (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
    const safari = ios && /Safari/i.test(ua) && !/CriOS|FxiOS|EdgiOS|OPiOS|DuckDuckGo/i.test(ua);
    const standalone =
      window.matchMedia('(display-mode: standalone)').matches ||
      (window.navigator as any).standalone === true;
    isIos = ios;
    isIosSafari = safari;
    isStandalone = standalone;
    if (standalone) {
      try {
        localStorage.setItem(INSTALL_DONE_KEY, '1');
      } catch {}
    }
  }

  function shouldAutoPromptInstall(): boolean {
    if (isStandalone) return false;
    try {
      if (localStorage.getItem(INSTALL_DONE_KEY) === '1') return false;
      const snoozeUntil = Number(localStorage.getItem(INSTALL_SNOOZE_KEY) || 0);
      if (snoozeUntil > Date.now()) return false;
    } catch {}
    return true;
  }

  function markInstallDone() {
    try {
      localStorage.setItem(INSTALL_DONE_KEY, '1');
    } catch {}
    showInstallHelp = false;
    toast('Great! Enjoy JaQScanner');
  }

  function snoozeInstall() {
    try {
      localStorage.setItem(INSTALL_SNOOZE_KEY, String(Date.now() + SNOOZE_MS));
    } catch {}
    showInstallHelp = false;
  }

  async function triggerNativeInstall() {
    if (!deferredInstallPrompt) return;
    try {
      deferredInstallPrompt.prompt();
      const choice = await deferredInstallPrompt.userChoice;
      if (choice?.outcome === 'accepted') {
        markInstallDone();
      } else {
        snoozeInstall();
      }
    } finally {
      deferredInstallPrompt = null;
    }
  }

  const activeDoc = $derived(docs.find((d) => d.id === activeDocId) || null);

  const filteredDocs = $derived.by(() => {
    let list = docs;
    if (activeFolder) list = list.filter((d) => d.folderId === activeFolder);
    const q = searchQuery.trim().toLowerCase();
    if (q) list = list.filter((d) => d.title.toLowerCase().includes(q));
    return list;
  });

  function toast(msg: string) {
    toastMsg = msg;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => (toastMsg = ''), 2400);
  }

  function applyTheme(mode: ThemeMode) {
    const resolved =
      mode === 'system'
        ? window.matchMedia('(prefers-color-scheme: light)').matches
          ? 'light'
          : 'dark'
        : mode;
    document.documentElement.setAttribute('data-theme', resolved);
    const meta = document.querySelector('meta[name="theme-color"]');
    if (meta) meta.setAttribute('content', resolved === 'dark' ? '#0D1412' : '#F2F5F4');
  }

  onMount(() => {
    detectInstallState();

    const onBeforeInstall = (e: Event) => {
      e.preventDefault();
      deferredInstallPrompt = e;
      if (shouldAutoPromptInstall()) {
        setTimeout(() => {
          if (!isStandalone && !showCamera && !cropData && !enhanceData && !activeDocId) {
            showInstallHelp = true;
          }
        }, 1200);
      }
    };

    const onAppInstalled = () => {
      isStandalone = true;
      deferredInstallPrompt = null;
      markInstallDone();
    };

    const displayMq = window.matchMedia('(display-mode: standalone)');
    const onDisplayChange = (e: MediaQueryListEvent) => {
      if (e.matches) {
        isStandalone = true;
        markInstallDone();
      }
    };

    window.addEventListener('beforeinstallprompt', onBeforeInstall);
    window.addEventListener('appinstalled', onAppInstalled);
    displayMq.addEventListener?.('change', onDisplayChange);

    // Auto-show install guide for iPhone/iPad users when not already installed
    if (isIos && shouldAutoPromptInstall()) {
      setTimeout(() => {
        if (!isStandalone && shouldAutoPromptInstall() && !showCamera && !cropData && !enhanceData && !activeDocId) {
          showInstallHelp = true;
        }
      }, 1200);
    }

    (async () => {
      const data = await loadAllData();
      docs = data.docs;
      folders = data.folders;
      settings = data.settings;
      applyTheme(settings.theme);
      loading = false;
      wasmReady = await warmUpWasm();
    })();

    return () => {
      window.removeEventListener('beforeinstallprompt', onBeforeInstall);
      window.removeEventListener('appinstalled', onAppInstalled);
      displayMq.removeEventListener?.('change', onDisplayChange);
    };
  });

  async function updateSettings(patch: Partial<AppSettings>) {
    settings = { ...settings, ...patch };
    applyTheme(settings.theme);
    await saveSettings(settings);
  }

  function triggerImport(filterOverride: FilterId | null = null, targetDocId: string | null = null) {
    forcedFilter = filterOverride;
    pendingDocId = targetDocId;
    fileInputEl?.click();
  }

  async function startCropFromUrl(url: string) {
    processingLabel = 'Detecting edges...';
    try {
      const quad: Quad = settings.autoCrop
        ? await detectEdges(url)
        : [
            [0.04, 0.04],
            [0.96, 0.04],
            [0.96, 0.96],
            [0.04, 0.96],
          ];
      cropData = { url, quad };
    } catch {
      cropData = {
        url,
        quad: [
          [0.06, 0.06],
          [0.94, 0.06],
          [0.94, 0.94],
          [0.06, 0.94],
        ],
      };
    } finally {
      processingLabel = '';
    }
  }

  async function handleFilePicked(e: Event) {
    const input = e.currentTarget as HTMLInputElement;
    const files = Array.from(input.files || []);
    input.value = '';
    if (!files.length) return;
    showCamera = false;
    processingLabel = 'Opening photo...';
    try {
      const loaded = await fileToDataUrl(files[0], 2000);
      await startCropFromUrl(loaded.dataUrl);
    } finally {
      processingLabel = '';
    }
  }

  async function handleCameraCapture(dataUrl: string) {
    showCamera = false;
    await startCropFromUrl(dataUrl);
  }

  async function handleCropConfirmed(origUrl: string, quad: Quad) {
    cropData = null;
    processingLabel = 'Straightening page...';
    try {
      const warped = await warpDocument(origUrl, quad, qualityToMaxDim(settings.quality));
      enhanceData = {
        originalUrl: origUrl,
        warpedUrl: warped.dataUrl,
        quad,
        filter: forcedFilter ?? settings.defaultFilter,
      };
      forcedFilter = null;
    } finally {
      processingLabel = '';
    }
  }

  async function handleEnhanceSaved(
    processedUrl: string,
    thumbUrl: string,
    filter: FilterId,
    brightness: number,
    contrast: number,
    addMore: boolean,
  ) {
    if (!enhanceData) return;
    const newPage: ScanPage = {
      id: uid(),
      originalDataUrl: enhanceData.originalUrl,
      processedDataUrl: processedUrl,
      thumbnailDataUrl: thumbUrl,
      width: 1200,
      height: 1600,
      quad: enhanceData.quad,
      rotation: 0,
      filter,
      brightness,
      contrast,
    };
    enhanceData = null;

    let targetDoc: ScanDoc;
    const existing = pendingDocId ? docs.find((d) => d.id === pendingDocId) : undefined;
    if (existing) {
      targetDoc = {
        ...existing,
        pages: [...existing.pages, newPage],
        updatedAt: Date.now(),
      };
      docs = [targetDoc, ...docs.filter((d) => d.id !== existing.id)];
    } else {
      const now = Date.now();
      const dt = new Date(now);
      const title = `JaQScanner ${dt.getMonth() + 1}-${dt.getDate()}-${dt.getFullYear()} ${String(dt.getHours()).padStart(2, '0')}.${String(dt.getMinutes()).padStart(2, '0')}`;
      targetDoc = {
        id: uid(),
        title,
        folderId: activeFolder,
        createdAt: now,
        updatedAt: now,
        pages: [newPage],
      };
      docs = [targetDoc, ...docs];
    }
    await saveDoc(targetDoc);

    if (addMore) {
      pendingDocId = targetDoc.id;
      showCamera = true;
      toast(`Page ${targetDoc.pages.length} added`);
    } else {
      pendingDocId = null;
      activeDocId = targetDoc.id;
      toast('Saved cleanly — zero watermark!');
    }
  }

  async function handleDocUpdate(updated: ScanDoc) {
    docs = [updated, ...docs.filter((d) => d.id !== updated.id)];
    await saveDoc(updated);
  }

  async function handleDocDelete(id: string) {
    docs = docs.filter((d) => d.id !== id);
    if (activeDocId === id) activeDocId = null;
    await deleteDoc(id);
    toast('Document deleted');
  }

  async function addFolder() {
    const name = newFolderName.trim();
    if (!name) return;
    const f: Folder = { id: uid(), name, createdAt: Date.now() };
    folders = [...folders, f].sort((a, b) => a.name.localeCompare(b.name));
    await saveFolder(f);
    newFolderName = '';
    showNewFolder = false;
    toast(`Folder "${name}" created`);
  }

  async function removeFolder(id: string) {
    folders = folders.filter((f) => f.id !== id);
    docs = docs.map((d) => (d.folderId === id ? { ...d, folderId: null } : d));
    if (activeFolder === id) activeFolder = null;
    await deleteFolder(id);
    toast('Folder removed');
  }

  async function mergeSelectedDocs() {
    const chosen = docs.filter((d) => mergeIds.includes(d.id));
    if (chosen.length < 2) return;
    const now = Date.now();
    const merged: ScanDoc = {
      id: uid(),
      title: `Merged PDF (${chosen.length} docs)`,
      folderId: null,
      createdAt: now,
      updatedAt: now,
      pages: chosen.flatMap((d) => d.pages.map((p) => ({ ...p, id: uid() }))),
    };
    docs = [merged, ...docs];
    await saveDoc(merged);
    showMerge = false;
    mergeIds = [];
    activeDocId = merged.id;
    toast(`Merged ${merged.pages.length} pages!`);
  }

  async function quickExportDoc(doc: ScanDoc, e: Event) {
    e.stopPropagation();
    const blob = buildPdfBlob(doc, settings.pageSize);
    await shareOrDownloadBlob(blob, `${sanitizeFileName(doc.title)}.pdf`, doc.title);
    toast('PDF exported');
  }

  async function runBackup() {
    processingLabel = 'Preparing backup...';
    try {
      const b = await createBackupBlob();
      await shareOrDownloadBlob(b.blob, b.fileName, 'JaQScanner Backup');
      toast(`Backed up ${b.docsCount} docs (${b.pagesCount} pages)`);
    } finally {
      processingLabel = '';
    }
  }

  async function handleRestorePicked(e: Event) {
    const input = e.currentTarget as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;
    processingLabel = 'Restoring backup...';
    try {
      const res = await restoreFromBackupFile(file);
      const fresh = await loadAllData();
      docs = fresh.docs;
      folders = fresh.folders;
      settings = fresh.settings;
      applyTheme(settings.theme);
      toast(`Restored ${res.docsCount} docs & ${res.pagesCount} pages`);
    } catch (err: any) {
      toast(err?.message || 'Invalid backup file');
    } finally {
      processingLabel = '';
    }
  }

  async function checkUpdates() {
    showUpdateModal = true;
    updateStatus = { loading: true, title: 'Checking for updates...', body: '' };
    try {
      const res = await fetch(RELEASES_API_URL, { headers: { Accept: 'application/vnd.github+json' } });
      if (!res.ok) throw new Error();
      const data = await res.json();
      const tag = String(data.tag_name || '').replace(/^v/, '');
      const cmp = (a: string, b: string) => {
        const pa = a.split('.').map((n) => parseInt(n, 10) || 0);
        const pb = b.split('.').map((n) => parseInt(n, 10) || 0);
        for (let i = 0; i < Math.max(pa.length, pb.length); i++) {
          if ((pa[i] || 0) !== (pb[i] || 0)) return (pa[i] || 0) - (pb[i] || 0);
        }
        return 0;
      };
      if (tag && cmp(tag, APP_VERSION) > 0) {
        updateStatus = {
          loading: false,
          title: `Update available: v${tag}`,
          body: String(data.body || 'A newer version of JaQScanner is live on GitHub Releases.'),
          url: data.html_url || RELEASES_URL,
        };
      } else {
        updateStatus = {
          loading: false,
          title: "You're up to date",
          body: `JaQScanner v${APP_VERSION} is the latest version available.`,
          url: RELEASES_URL,
        };
      }
    } catch {
      updateStatus = {
        loading: false,
        title: "Couldn't check updates",
        body: 'Check your internet connection or open GitHub Releases directly.',
        url: RELEASES_URL,
      };
    }
  }

  const totalPages = $derived(docs.reduce((sum, d) => sum + d.pages.length, 0));
</script>

<input bind:this={fileInputEl} type="file" accept="image/*" hidden onchange={handleFilePicked} />
<input bind:this={backupInputEl} type="file" accept=".json,.jaqbackup.json,application/json" hidden onchange={handleRestorePicked} />

<div class="app-shell">
  <!-- Sticky Blurred Header -->
  <header class="top-bar">
    <img src="./icons/icon-192.png" alt="JaQScanner" class="brand-mark" />
    <h1 class="top-title">
      {#if tab === 'home'}JaQScanner{:else if tab === 'files'}Files{:else if tab === 'tools'}Tools{:else}Settings{/if}
    </h1>
    {#if wasmReady}
      <span class="wasm-badge">RUST WASM</span>
    {/if}
  </header>

  <!-- Main Scroll Area -->
  <main class="scroll-body">
    {#if tab === 'home'}
      <div class="quick-grid">
        <button class="quick-tile" onclick={() => { pendingDocId = null; forcedFilter = null; showCamera = true; }}>
          <div class="quick-icon">
            <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z"/><circle cx="12" cy="13" r="4"/></svg>
          </div>
          <span>Scan PDF</span>
        </button>
        <button class="quick-tile" onclick={() => triggerImport(null, null)}>
          <div class="quick-icon">
            <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="3"/><circle cx="8.5" cy="8.5" r="1.5"/><path d="M21 15l-5-5L5 21"/></svg>
          </div>
          <span>Import</span>
        </button>
        <button class="quick-tile" onclick={() => { mergeIds = []; showMerge = true; }}>
          <div class="quick-icon">
            <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><path d="M12 18v-6M9 15h6"/></svg>
          </div>
          <span>Merge</span>
        </button>
        <button class="quick-tile" onclick={() => triggerImport(3, null)}>
          <div class="quick-icon">
            <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 7V4h16v3M9 20h6M12 4v16"/></svg>
          </div>
          <span>B&W Scan</span>
        </button>
      </div>

      <div class="section-row">
        <h2 class="section-title">Recent Documents</h2>
        {#if docs.length > 0}
          <button style="color:var(--brand-soft); font-size:13px; font-weight:600;" onclick={() => (tab = 'files')}>See all</button>
        {/if}
      </div>

      {#if loading}
        <div class="empty-box"><span class="spinner"></span></div>
      {:else if docs.length === 0}
        <div class="empty-box">
          <div class="quick-icon" style="width:54px; height:54px; border-radius:16px;">
            <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
          </div>
          <div style="font-size:16px; font-weight:600;">No scans yet</div>
          <div style="font-size:13px; color:var(--text-soft); max-width:260px; line-height:1.45;">
            Tap <strong>Scan PDF</strong> to turn paper, ID cards, or notes into crisp watermark-free PDFs — 100% offline.
          </div>
          <button class="btn-primary" style="margin-top:6px; border-radius:999px;" onclick={() => { pendingDocId = null; showCamera = true; }}>
            Start Scanning
          </button>
        </div>
      {:else}
        {#each docs.slice(0, 12) as doc (doc.id)}
          <div class="doc-card" role="button" tabindex="0" onclick={() => (activeDocId = doc.id)} onkeydown={(e) => e.key === 'Enter' && (activeDocId = doc.id)}>
            <img src={doc.pages[0]?.thumbnailDataUrl} alt={doc.title} class="doc-thumb" />
            <div class="doc-info">
              <div class="doc-title">{doc.title}</div>
              <div class="doc-meta">{doc.pages.length} {doc.pages.length === 1 ? 'page' : 'pages'} • {formatRelativeDate(doc.updatedAt)} • {estimateDocSize(doc)}</div>
              <span class="pill">No watermark</span>
            </div>
            <button
              class="quick-icon"
              style="width:36px; height:36px; border-radius:10px; flex-shrink:0;"
              onclick={(e) => quickExportDoc(doc, e)}
              aria-label="Share PDF"
            >
              <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8"/><polyline points="16 6 12 2 8 6"/><line x1="12" y1="2" x2="12" y2="15"/></svg>
            </button>
          </div>
        {/each}
      {/if}

    {:else if tab === 'files'}
      <div style="display:flex; gap:8px; margin-bottom:10px;">
        <input class="search-input" bind:value={searchQuery} placeholder="Search documents..." />
        <button class="btn-secondary" style="padding:0 14px; flex-shrink:0;" onclick={() => (gridView = !gridView)} aria-label="Toggle view">
          {#if gridView}
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01"/></svg>
          {:else}
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="7"/><rect x="14" y="3" width="7" height="7"/><rect x="14" y="14" width="7" height="7"/><rect x="3" y="14" width="7" height="7"/></svg>
          {/if}
        </button>
      </div>

      <div class="chip-row">
        <button class="chip" class:active={activeFolder === null} onclick={() => (activeFolder = null)}>All ({docs.length})</button>
        {#each folders as f (f.id)}
          <button
            class="chip"
            class:active={activeFolder === f.id}
            onclick={() => (activeFolder = f.id)}
            oncontextmenu={(e) => { e.preventDefault(); removeFolder(f.id); }}
          >{f.name}</button>
        {/each}
        <button class="chip" onclick={() => (showNewFolder = true)}>+ Folder</button>
      </div>

      {#if filteredDocs.length === 0}
        <div class="empty-box">
          <div style="font-size:15px; font-weight:600;">No matching documents</div>
          <div style="font-size:13px; color:var(--text-soft);">Scan or import a page to start building your offline PDF library.</div>
        </div>
      {:else if gridView}
        <div class="doc-grid">
          {#each filteredDocs as doc (doc.id)}
            <button class="doc-grid-card" onclick={() => (activeDocId = doc.id)}>
              <img src={doc.pages[0]?.thumbnailDataUrl} alt={doc.title} />
              <div class="doc-grid-body">
                <div class="doc-title" style="font-size:13.5px;">{doc.title}</div>
                <div class="doc-meta" style="margin:0;">{doc.pages.length}p • {estimateDocSize(doc)}</div>
              </div>
            </button>
          {/each}
        </div>
      {:else}
        {#each filteredDocs as doc (doc.id)}
          <div class="doc-card" role="button" tabindex="0" onclick={() => (activeDocId = doc.id)} onkeydown={(e) => e.key === 'Enter' && (activeDocId = doc.id)}>
            <img src={doc.pages[0]?.thumbnailDataUrl} alt={doc.title} class="doc-thumb" />
            <div class="doc-info">
              <div class="doc-title">{doc.title}</div>
              <div class="doc-meta">{doc.pages.length} {doc.pages.length === 1 ? 'page' : 'pages'} • {formatRelativeDate(doc.updatedAt)} • {estimateDocSize(doc)}</div>
            </div>
            <button class="quick-icon" style="width:36px; height:36px;" onclick={(e) => quickExportDoc(doc, e)} aria-label="Export PDF">
              <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8"/><polyline points="16 6 12 2 8 6"/><line x1="12" y1="2" x2="12" y2="15"/></svg>
            </button>
          </div>
        {/each}
      {/if}

    {:else if tab === 'tools'}
      <p class="section-label">Powered by Rust / WebAssembly — 100% Free</p>
      <div class="settings-card" style="padding-top:4px;">
        <button class="settings-row" onclick={() => { pendingDocId = null; forcedFilter = 1; showCamera = true; }}>
          <div class="quick-icon"><svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z"/><circle cx="12" cy="13" r="4"/></svg></div>
          <span class="row-label"><strong>Smart Document Scan</strong><br/><span style="font-size:12px; color:var(--text-soft);">Auto edge detect & perspective flatten</span></span>
        </button>
        <button class="settings-row" onclick={() => triggerImport(1, null)}>
          <div class="quick-icon"><svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2l2.4 7.4H22l-6 4.6 2.3 7L12 16.5 5.7 21l2.3-7-6-4.6h7.6z"/></svg></div>
          <span class="row-label"><strong>Magic Pro Enhance</strong><br/><span style="font-size:12px; color:var(--text-soft);">White paper & sharp ink cleanup</span></span>
        </button>
        <button class="settings-row" onclick={() => triggerImport(2, null)}>
          <div class="quick-icon"><svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="5"/><path d="M12 1v2M12 21v2M4.22 4.22l1.42 1.42M18.36 18.36l1.42 1.42M1 12h2M21 12h2"/></svg></div>
          <span class="row-label"><strong>Remove Shadows</strong><br/><span style="font-size:12px; color:var(--text-soft);">Flatten uneven phone & desk shadows</span></span>
        </button>
        <button class="settings-row" onclick={() => triggerImport(3, null)}>
          <div class="quick-icon"><svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="9"/><path d="M12 3v18"/></svg></div>
          <span class="row-label"><strong>B&W Crisp Print</strong><br/><span style="font-size:12px; color:var(--text-soft);">Adaptive thresholding for clean text</span></span>
        </button>
        <button class="settings-row" onclick={() => { mergeIds = []; showMerge = true; }}>
          <div class="quick-icon"><svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><path d="M12 18v-6M9 15h6"/></svg></div>
          <span class="row-label"><strong>Merge Multiple Docs</strong><br/><span style="font-size:12px; color:var(--text-soft);">Combine scans into one PDF</span></span>
        </button>
        <button class="settings-row" onclick={runBackup}>
          <div class="quick-icon"><svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg></div>
          <span class="row-label"><strong>Backup Library</strong><br/><span style="font-size:12px; color:var(--text-soft);">Save to Files, iCloud Drive, or Google Drive</span></span>
        </button>
      </div>

    {:else if tab === 'settings'}
      <div class="hero-card">
        <img src="./icons/icon-192.png" alt="JaQScanner" class="hero-logo" />
        <div style="flex:1; min-width:0;">
          <div style="display:flex; align-items:center; gap:8px; margin-bottom:4px;">
            <span style="font-size:19px; font-weight:700; color:#fff;">JaQScanner</span>
            <span class="pill" style="background:rgba(16,185,129,0.22); color:#6ee7b7; border:1px solid rgba(16,185,129,0.45);">v{APP_VERSION}</span>
          </div>
          <div style="font-size:12px; color:#b7ddd0;">{docs.length} docs • {totalPages} pages • No Ads</div>
        </div>
      </div>

      <div class="settings-card">
        <h3>Install App (No PC / No Signing)</h3>
        <button class="settings-row" onclick={() => (showInstallHelp = true)}>
          <span class="row-label">Add to iPhone / Android Home Screen</span>
          <span class="row-val">Guide ›</span>
        </button>
      </div>

      <div class="settings-card">
        <h3>New Scans</h3>
        <button class="settings-row" onclick={() => updateSettings({ autoCrop: !settings.autoCrop })}>
          <span class="row-label">Auto-detect page edges</span>
          <span class="toggle" class:on={settings.autoCrop}></span>
        </button>
        <button
          class="settings-row"
          onclick={() => {
            const idx = FILTERS.findIndex((f) => f.id === settings.defaultFilter);
            const next = FILTERS[(idx + 1) % FILTERS.length].id;
            updateSettings({ defaultFilter: next });
          }}
        >
          <span class="row-label">Default filter</span>
          <span class="row-val">{FILTERS.find((f) => f.id === settings.defaultFilter)?.name} ›</span>
        </button>
        <button
          class="settings-row"
          onclick={() => {
            const order: PageSizeMode[] = ['A4', 'Letter', 'Fit'];
            updateSettings({ pageSize: order[(order.indexOf(settings.pageSize) + 1) % order.length] });
          }}
        >
          <span class="row-label">PDF page size</span>
          <span class="row-val">{settings.pageSize} ›</span>
        </button>
        <button
          class="settings-row"
          onclick={() => {
            const order: PdfQualityMode[] = ['High', 'Medium', 'Compact'];
            updateSettings({ quality: order[(order.indexOf(settings.quality) + 1) % order.length] });
          }}
        >
          <span class="row-label">Scan quality</span>
          <span class="row-val">{settings.quality} ›</span>
        </button>
        <button
          class="settings-row"
          onclick={() => {
            const order: ThemeMode[] = ['dark', 'light', 'system'];
            updateSettings({ theme: order[(order.indexOf(settings.theme) + 1) % order.length] });
          }}
        >
          <span class="row-label">Appearance</span>
          <span class="row-val" style="text-transform:capitalize;">{settings.theme} ›</span>
        </button>
      </div>

      <div class="settings-card">
        <h3>Backup & Restore</h3>
        <button class="settings-row" onclick={runBackup}>
          <span class="row-label">Back up to Local / Drive</span>
          <span class="row-val">.json ›</span>
        </button>
        <button class="settings-row" onclick={() => backupInputEl?.click()}>
          <span class="row-label">Restore from backup</span>
          <span class="row-val">Local / Drive ›</span>
        </button>
        <p class="settings-note">Back up all scans, folders, and settings to your phone, iCloud Drive, or Google Drive.</p>
      </div>

      <div class="settings-card">
        <h3>Updates</h3>
        <button class="settings-row" onclick={checkUpdates}>
          <span class="row-label">Check for updates</span>
          <span class="row-val">v{APP_VERSION} ›</span>
        </button>
        <a class="settings-row" style="text-decoration:none;" href={RELEASES_URL} target="_blank" rel="noreferrer">
          <span class="row-label">Android APK & iOS IPA Releases</span>
          <span class="row-val">GitHub ›</span>
        </a>
      </div>

      <div class="settings-card">
        <h3>About</h3>
        <div class="settings-row">
          <span class="row-label">Engine</span>
          <span class="row-val">{wasmReady ? 'Rust / WASM (Worker)' : 'Initializing...'}</span>
        </div>
        <a class="settings-row" style="text-decoration:none;" href={REPO_URL} target="_blank" rel="noreferrer">
          <span class="row-label">Source code</span>
          <span class="row-val">GitHub ›</span>
        </a>
        <p class="settings-note">
          All scanning, cropping, enhancement, and PDF generation run 100% locally in your browser — no ads, no watermarks, no cloud upload.
        </p>
      </div>
    {/if}
  </main>

  <!-- Floating Scan Button -->
  {#if tab === 'home' || tab === 'files'}
    <button class="fab-scan" onclick={() => { pendingDocId = null; forcedFilter = null; showCamera = true; }}>
      <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4"><path d="M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z"/><circle cx="12" cy="13" r="4"/></svg>
      Scan
    </button>
  {/if}

  <!-- Frosted Bottom Tab Bar -->
  <nav class="tab-bar">
    <button class="tab-btn" class:active={tab === 'home'} onclick={() => (tab = 'home')}>
      <svg width="22" height="22" viewBox="0 0 24 24" fill={tab === 'home' ? 'currentColor' : 'none'} stroke="currentColor" stroke-width="2"><path d="M3 9.5L12 3l9 6.5V20a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1z"/></svg>
      <span>Home</span>
    </button>
    <button class="tab-btn" class:active={tab === 'files'} onclick={() => (tab = 'files')}>
      <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
      <span>Files</span>
    </button>
    <button class="tab-btn" class:active={tab === 'tools'} onclick={() => (tab = 'tools')}>
      <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/></svg>
      <span>Tools</span>
    </button>
    <button class="tab-btn" class:active={tab === 'settings'} onclick={() => (tab = 'settings')}>
      <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9c.26.604.852.997 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
      <span>Settings</span>
    </button>
  </nav>
</div>

<!-- Overlays -->
{#if showCamera}
  <CameraModal onCapture={handleCameraCapture} onPickFiles={() => triggerImport(forcedFilter, pendingDocId)} onClose={() => (showCamera = false)} />
{/if}

{#if cropData}
  <CropEditor imageUrl={cropData.url} initialQuad={cropData.quad} onConfirm={handleCropConfirmed} onCancel={() => (cropData = null)} />
{/if}

{#if enhanceData}
  <EnhanceEditor
    warpedUrl={enhanceData.warpedUrl}
    defaultFilter={enhanceData.filter}
    quality={settings.quality}
    onSave={handleEnhanceSaved}
    onBack={() => (enhanceData = null)}
  />
{/if}

{#if activeDoc}
  <DocViewer
    doc={activeDoc}
    {folders}
    pageSize={settings.pageSize}
    onUpdate={handleDocUpdate}
    onDelete={handleDocDelete}
    onAddPage={() => { pendingDocId = activeDoc.id; activeDocId = null; showCamera = true; }}
    onClose={() => (activeDocId = null)}
    onToast={toast}
  />
{/if}

{#if processingLabel}
  <div class="modal-backdrop" style="align-items:center;">
    <div style="padding:20px 26px; border-radius:18px; background:#071f18; border:1px solid rgba(16,185,129,0.4); display:flex; align-items:center; gap:12px; color:#fff; font-size:14px; font-weight:600;">
      <span class="spinner"></span>
      {processingLabel}
    </div>
  </div>
{/if}

{#if showNewFolder}
  <div class="modal-backdrop" onclick={() => (showNewFolder = false)} role="presentation">
    <div class="modal-sheet" onclick={(e) => e.stopPropagation()} role="dialog">
      <div class="sheet-handle"></div>
      <h3 style="margin:0 0 12px; font-size:16px;">New Folder</h3>
      <input class="search-input" bind:value={newFolderName} placeholder="e.g. Receipts, ID Cards, Notes" />
      <div style="display:flex; gap:10px; margin-top:14px;">
        <button class="btn-secondary" style="flex:1;" onclick={() => (showNewFolder = false)}>Cancel</button>
        <button class="btn-primary" style="flex:1;" onclick={addFolder}>Create</button>
      </div>
    </div>
  </div>
{/if}

{#if showMerge}
  <div class="modal-backdrop" onclick={() => (showMerge = false)} role="presentation">
    <div class="modal-sheet" onclick={(e) => e.stopPropagation()} role="dialog">
      <div class="sheet-handle"></div>
      <h3 style="margin:0 0 12px; font-size:16px;">Merge Documents</h3>
      {#if docs.length < 2}
        <p style="color:var(--text-soft); font-size:13px;">Scan at least 2 documents to merge them into one PDF.</p>
      {:else}
        <div style="max-height:260px; overflow-y:auto;">
          {#each docs as d (d.id)}
            <button
              class="doc-card"
              style="border-color:{mergeIds.includes(d.id) ? '#10b981' : 'var(--border)'};"
              onclick={() => {
                mergeIds = mergeIds.includes(d.id) ? mergeIds.filter((x) => x !== d.id) : [...mergeIds, d.id];
              }}
            >
              <img src={d.pages[0]?.thumbnailDataUrl} alt={d.title} class="doc-thumb" style="width:38px; height:48px;" />
              <div class="doc-info">
                <div class="doc-title" style="font-size:14px;">{d.title}</div>
                <div class="doc-meta" style="margin:0;">{d.pages.length} pages</div>
              </div>
              <span class="pill" style="background:{mergeIds.includes(d.id) ? '#059669' : 'var(--surface-elevated)'}; color:{mergeIds.includes(d.id) ? '#fff' : 'var(--text-soft)'};">
                {mergeIds.includes(d.id) ? 'Selected' : 'Select'}
              </span>
            </button>
          {/each}
        </div>
        <button class="btn-primary" style="width:100%; margin-top:10px;" disabled={mergeIds.length < 2} onclick={mergeSelectedDocs}>
          Merge {mergeIds.length} Docs
        </button>
      {/if}
    </div>
  </div>
{/if}

{#if showInstallHelp && !isStandalone}
  <div class="modal-backdrop" onclick={snoozeInstall} role="presentation">
    <div class="modal-sheet install-sheet" onclick={(e) => e.stopPropagation()} role="dialog" tabindex="-1" onkeydown={(e) => e.key === 'Escape' && snoozeInstall()}>
      <div class="sheet-handle"></div>
      <div class="install-head">
        <img src="./icons/icon-192.png" alt="JaQScanner" class="install-icon" />
        <div style="flex:1; min-width:0;">
          <h3 style="margin:0 0 3px; font-size:18px; font-weight:700;">Install JaQScanner</h3>
          <div style="font-size:12.5px; color:var(--text-soft);">Full-screen • Offline • Zero ads • No PC</div>
        </div>
      </div>

      {#if deferredInstallPrompt}
        <p style="font-size:13.5px; color:var(--text-mid); line-height:1.5; margin:12px 0 16px;">
          Install JaQScanner on your home screen for instant launch, offline scanning, and a native app experience.
        </p>
        <div style="display:flex; gap:10px;">
          <button class="btn-secondary" style="flex:1;" onclick={snoozeInstall}>Later</button>
          <button class="btn-primary" style="flex:1.4;" onclick={triggerNativeInstall}>Install App</button>
        </div>
      {:else if isIos}
        <div class="install-steps">
          <div class="install-step">
            <span class="step-num">1</span>
            <span class="step-txt">
              Tap the <strong>Share</strong> button
              <span class="ios-share-badge" aria-hidden="true">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.3"><path d="M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8"/><polyline points="16 6 12 2 8 6"/><line x1="12" y1="2" x2="12" y2="15"/></svg>
              </span>
              {#if isIosSafari}at the bottom of Safari{:else}in your browser toolbar{/if}
            </span>
          </div>
          <div class="install-step">
            <span class="step-num">2</span>
            <span class="step-txt">Scroll down &amp; tap <strong>Add to Home Screen</strong></span>
          </div>
          <div class="install-step">
            <span class="step-num">3</span>
            <span class="step-txt">Tap <strong>Add</strong> — then open from your Home Screen (no browser bar, no 7-day expiry!)</span>
          </div>
        </div>
        <div class="safari-arrow">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#10B981" stroke-width="2.4" stroke-linecap="round"><path d="M12 5v14M5 12l7 7 7-7"/></svg>
        </div>
        <div style="display:flex; gap:10px; margin-top:4px;">
          <button class="btn-secondary" style="flex:1;" onclick={snoozeInstall}>Later</button>
          <button class="btn-primary" style="flex:1.25;" onclick={markInstallDone}>Already Installed</button>
        </div>
      {:else}
        <p style="font-size:13.5px; color:var(--text-mid); line-height:1.5; margin:12px 0 16px;">
          Open your browser menu (<strong>⋮</strong> or <strong>Share</strong>) and tap <strong>Install app</strong> / <strong>Add to Home screen</strong> for full-screen offline access.
        </p>
        <div style="display:flex; gap:10px;">
          <button class="btn-secondary" style="flex:1;" onclick={snoozeInstall}>Later</button>
          <button class="btn-primary" style="flex:1.2;" onclick={markInstallDone}>Already Installed</button>
        </div>
      {/if}
    </div>
  </div>
{/if}

{#if showUpdateModal}
  <div class="modal-backdrop" onclick={() => (showUpdateModal = false)} role="presentation">
    <div class="modal-sheet" onclick={(e) => e.stopPropagation()} role="dialog">
      <div class="sheet-handle"></div>
      {#if updateStatus.loading}
        <div style="padding:24px; display:flex; align-items:center; justify-content:center; gap:12px;">
          <span class="spinner"></span>
          <span>Checking GitHub Releases...</span>
        </div>
      {:else}
        <h3 style="margin:0 0 8px; font-size:17px;">{updateStatus.title}</h3>
        <p style="font-size:13px; color:var(--text-soft); line-height:1.5; white-space:pre-line; margin:0 0 14px;">{updateStatus.body}</p>
        <div style="display:flex; gap:10px;">
          <button class="btn-secondary" style="flex:1;" onclick={() => (showUpdateModal = false)}>Close</button>
          {#if updateStatus.url}
            <a class="btn-primary" style="flex:1; text-decoration:none;" href={updateStatus.url} target="_blank" rel="noreferrer">Open GitHub</a>
          {/if}
        </div>
      {/if}
    </div>
  </div>
{/if}

{#if toastMsg}
  <div class="toast">{toastMsg}</div>
{/if}
