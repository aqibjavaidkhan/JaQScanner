<script lang="ts">
  import { buildPdfBlob, sanitizeFileName, shareOrDownloadBlob } from '../lib/pdf';
  import { runLazyOcr } from '../lib/scanner';
  import type { Folder, PageSizeMode, ScanDoc } from '../lib/types';

  let {
    doc,
    folders,
    pageSize,
    onUpdate,
    onDelete,
    onAddPage,
    onClose,
    onToast,
  }: {
    doc: ScanDoc;
    folders: Folder[];
    pageSize: PageSizeMode;
    onUpdate: (updated: ScanDoc) => void;
    onDelete: (id: string) => void;
    onAddPage: () => void;
    onClose: () => void;
    onToast: (msg: string) => void;
  } = $props();

  let pageIndex = $state(0);
  let showExport = $state(false);
  let showRename = $state(false);
  let renameVal = $state(doc.title);
  let showOcr = $state(false);
  let ocrLang = $state('eng');
  let ocrText = $state('');
  let ocrBusy = $state(false);
  let ocrPct = $state(0);

  const safeIndex = $derived(Math.min(pageIndex, Math.max(0, doc.pages.length - 1)));
  const currentPage = $derived(doc.pages[safeIndex]);

  async function exportPdf() {
    const blob = buildPdfBlob(doc, pageSize);
    const mode = await shareOrDownloadBlob(blob, `${sanitizeFileName(doc.title)}.pdf`, doc.title);
    onToast(mode === 'shared' ? 'Ready to share PDF!' : 'PDF downloaded (no watermark)');
    showExport = false;
  }

  async function saveCurrentImage() {
    if (!currentPage) return;
    const res = await fetch(currentPage.processedDataUrl);
    const blob = await res.blob();
    await shareOrDownloadBlob(blob, `${sanitizeFileName(doc.title)}_p${safeIndex + 1}.jpg`, doc.title);
    onToast('Image saved');
    showExport = false;
  }

  function movePage(dir: -1 | 1) {
    const target = safeIndex + dir;
    if (target < 0 || target >= doc.pages.length) return;
    const copy = [...doc.pages];
    [copy[safeIndex], copy[target]] = [copy[target], copy[safeIndex]];
    onUpdate({ ...doc, pages: copy, updatedAt: Date.now() });
    pageIndex = target;
  }

  function removePage() {
    if (doc.pages.length <= 1) {
      onDelete(doc.id);
      return;
    }
    const copy = doc.pages.filter((_, i) => i !== safeIndex);
    onUpdate({ ...doc, pages: copy, updatedAt: Date.now() });
    pageIndex = Math.max(0, safeIndex - 1);
  }

  function commitRename() {
    const trimmed = renameVal.trim();
    if (trimmed) onUpdate({ ...doc, title: trimmed, updatedAt: Date.now() });
    showRename = false;
  }

  async function extractOcr() {
    if (!currentPage) return;
    showOcr = true;
    ocrBusy = true;
    ocrPct = 0;
    ocrText = '';
    try {
      const text = await runLazyOcr(currentPage.processedDataUrl, ocrLang, (p) => (ocrPct = p));
      ocrText = text || 'No text detected on this page.';
    } catch {
      ocrText = 'OCR requires an internet connection on first use to download the selected language model.';
    } finally {
      ocrBusy = false;
    }
  }

  async function copyOcr() {
    await navigator.clipboard.writeText(ocrText);
    onToast('Text copied to clipboard');
  }
</script>

<div class="full-overlay">
  <div class="doc-top">
    <button class="hdr-btn" onclick={onClose} aria-label="Back">
      <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><path d="M19 12H5M12 19l-7-7 7-7"/></svg>
    </button>
    <button class="title-btn" onclick={() => { renameVal = doc.title; showRename = true; }}>
      <span class="dt">{doc.title}</span>
      <span class="ds">{doc.pages.length} {doc.pages.length === 1 ? 'page' : 'pages'} • No watermark</span>
    </button>
    <button class="hdr-btn" onclick={() => (showExport = true)} aria-label="Export">
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8"/><polyline points="16 6 12 2 8 6"/><line x1="12" y1="2" x2="12" y2="15"/></svg>
    </button>
  </div>

  <div class="doc-stage">
    {#if currentPage}
      <img src={currentPage.processedDataUrl} alt="Page {safeIndex + 1}" class="stage-img" />
    {/if}
    {#if doc.pages.length > 1}
      <div class="page-pill">{safeIndex + 1} / {doc.pages.length}</div>
    {/if}
  </div>

  {#if doc.pages.length > 1}
    <div class="thumb-strip">
      {#each doc.pages as p, i}
        <button class="pg-thumb" class:active={i === safeIndex} onclick={() => (pageIndex = i)}>
          <img src={p.thumbnailDataUrl} alt="Page {i + 1}" />
          <span>{i + 1}</span>
        </button>
      {/each}
    </div>
  {/if}

  <div class="doc-bar">
    <button class="bar-btn" onclick={onAddPage}>
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/></svg>
      <span>Add</span>
    </button>
    <button class="bar-btn" onclick={() => movePage(-1)} disabled={safeIndex === 0}>
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M15 18l-6-6 6-6"/></svg>
      <span>Left</span>
    </button>
    <button class="bar-btn" onclick={() => movePage(1)} disabled={safeIndex >= doc.pages.length - 1}>
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 18l6-6-6-6"/></svg>
      <span>Right</span>
    </button>
    <button class="bar-btn" onclick={extractOcr}>
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 7V4h16v3M9 20h6M12 4v16"/></svg>
      <span>OCR</span>
    </button>
    <button class="bar-btn danger" onclick={removePage}>
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 6h18M8 6V4h8v2M19 6l-1 14H6L5 6"/></svg>
      <span>Delete</span>
    </button>
  </div>
</div>

{#if showExport}
  <div class="modal-backdrop" onclick={() => (showExport = false)} role="presentation">
    <div class="modal-sheet" onclick={(e) => e.stopPropagation()} role="dialog">
      <div class="sheet-handle"></div>
      <h3 style="margin:0 0 14px; font-size:17px;">Export & Share</h3>

      <button class="exp-row primary" onclick={exportPdf}>
        <div class="exp-ico">
          <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="#34d399" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
        </div>
        <div style="flex:1; text-align:left;">
          <div style="font-weight:600; font-size:15px;">Share / Save PDF ({pageSize})</div>
          <div style="font-size:12px; color:var(--text-soft);">Clean multi-page PDF • Zero watermark</div>
        </div>
        <span class="pill">Free</span>
      </button>

      <button class="exp-row" onclick={saveCurrentImage}>
        <div class="exp-ico plain">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="3"/><circle cx="8.5" cy="8.5" r="1.5"/><path d="M21 15l-5-5L5 21"/></svg>
        </div>
        <div style="flex:1; text-align:left;">
          <div style="font-weight:600; font-size:15px;">Save Current Page (JPG)</div>
          <div style="font-size:12px; color:var(--text-soft);">High-res image to Photos or Files</div>
        </div>
      </button>

      <button class="exp-row" onclick={() => { showExport = false; extractOcr(); }}>
        <div class="exp-ico plain">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 7V4h16v3M9 20h6M12 4v16"/></svg>
        </div>
        <div style="flex:1; text-align:left;">
          <div style="font-weight:600; font-size:15px;">Extract Text (OCR)</div>
          <div style="font-size:12px; color:var(--text-soft);">English, Hindi, Bangla, Arabic</div>
        </div>
      </button>

      {#if folders.length > 0}
        <div style="margin:12px 0 6px; font-size:12px; color:var(--text-soft);">Move to folder</div>
        <div class="chip-row">
          <button class="chip" class:active={!doc.folderId} onclick={() => { onUpdate({ ...doc, folderId: null, updatedAt: Date.now() }); onToast('Moved to All Files'); }}>None</button>
          {#each folders as f}
            <button class="chip" class:active={doc.folderId === f.id} onclick={() => { onUpdate({ ...doc, folderId: f.id, updatedAt: Date.now() }); onToast(`Moved to ${f.name}`); }}>{f.name}</button>
          {/each}
        </div>
      {/if}
    </div>
  </div>
{/if}

{#if showRename}
  <div class="modal-backdrop" onclick={() => (showRename = false)} role="presentation">
    <div class="modal-sheet" onclick={(e) => e.stopPropagation()} role="dialog">
      <div class="sheet-handle"></div>
      <h3 style="margin:0 0 12px; font-size:16px;">Rename Document</h3>
      <input class="search-input" bind:value={renameVal} placeholder="Document name" />
      <div style="display:flex; gap:10px; margin-top:14px;">
        <button class="btn-secondary" style="flex:1;" onclick={() => (showRename = false)}>Cancel</button>
        <button class="btn-primary" style="flex:1;" onclick={commitRename}>Save</button>
      </div>
    </div>
  </div>
{/if}

{#if showOcr}
  <div class="modal-backdrop" onclick={() => (showOcr = false)} role="presentation">
    <div class="modal-sheet" onclick={(e) => e.stopPropagation()} role="dialog">
      <div class="sheet-handle"></div>
      <div style="display:flex; align-items:center; justify-content:space-between; margin-bottom:10px;">
        <h3 style="margin:0; font-size:16px;">Extract Text (OCR)</h3>
        <select bind:value={ocrLang} onchange={extractOcr} class="lang-sel">
          <option value="eng">English</option>
          <option value="hin">Hindi</option>
          <option value="ben">Bangla</option>
          <option value="ara">Arabic</option>
          <option value="urd">Urdu</option>
        </select>
      </div>
      {#if ocrBusy}
        <div style="padding:26px; display:flex; flex-direction:column; align-items:center; gap:10px; color:var(--text-soft);">
          <span class="spinner"></span>
          <span>Reading text... {ocrPct}%</span>
        </div>
      {:else}
        <textarea class="ocr-box" readonly value={ocrText}></textarea>
        <div style="display:flex; gap:10px; margin-top:12px;">
          <button class="btn-secondary" style="flex:1;" onclick={() => (showOcr = false)}>Close</button>
          <button class="btn-primary" style="flex:1;" onclick={copyOcr}>Copy Text</button>
        </div>
      {/if}
    </div>
  </div>
{/if}

<style>
  .doc-top {
    display: flex;
    align-items: center;
    gap: 10px;
    padding: calc(var(--safe-top) + 10px) 14px 10px;
    background: #0d1412;
    border-bottom: 1px solid #1f2e2a;
  }
  .hdr-btn {
    width: 38px;
    height: 38px;
    border-radius: 50%;
    background: rgba(255, 255, 255, 0.08);
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
  }
  .title-btn {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    align-items: flex-start;
  }
  .dt {
    font-size: 15px;
    font-weight: 600;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
    max-width: 100%;
  }
  .ds {
    font-size: 11px;
    color: #8ba89e;
  }
  .doc-stage {
    flex: 1;
    position: relative;
    display: flex;
    align-items: center;
    justify-content: center;
    padding: 16px;
    background: #070d0b;
    overflow: hidden;
  }
  .stage-img {
    max-width: 100%;
    max-height: 100%;
    object-fit: contain;
    border-radius: 8px;
    box-shadow: 0 18px 40px rgba(0, 0, 0, 0.55);
  }
  .page-pill {
    position: absolute;
    bottom: 14px;
    left: 50%;
    transform: translateX(-50%);
    padding: 4px 12px;
    border-radius: 999px;
    background: rgba(7, 31, 24, 0.9);
    border: 1px solid rgba(16, 185, 129, 0.35);
    font-size: 12px;
    font-weight: 600;
  }
  .thumb-strip {
    display: flex;
    gap: 8px;
    overflow-x: auto;
    padding: 10px 14px;
    background: #101916;
    border-top: 1px solid #1f2e2a;
  }
  .pg-thumb {
    position: relative;
    flex-shrink: 0;
    border-radius: 7px;
    overflow: hidden;
    border: 2px solid transparent;
  }
  .pg-thumb.active {
    border-color: #10b981;
  }
  .pg-thumb img {
    width: 42px;
    height: 54px;
    object-fit: cover;
    display: block;
  }
  .pg-thumb span {
    position: absolute;
    bottom: 2px;
    right: 3px;
    font-size: 9px;
    font-weight: 700;
    padding: 1px 4px;
    border-radius: 4px;
    background: rgba(0, 0, 0, 0.7);
  }
  .doc-bar {
    display: grid;
    grid-template-columns: repeat(5, 1fr);
    padding: 10px 8px calc(var(--safe-bottom) + 12px);
    background: #0d1412;
    border-top: 1px solid #1f2e2a;
  }
  .bar-btn {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 4px;
    font-size: 11px;
    color: #bccec8;
  }
  .bar-btn:disabled {
    opacity: 0.35;
  }
  .bar-btn.danger {
    color: #ff6b6b;
  }
  .exp-row {
    width: 100%;
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 12px;
    border-radius: 14px;
    background: var(--surface);
    border: 1px solid var(--border);
    margin-bottom: 10px;
  }
  .exp-row.primary {
    background: rgba(16, 185, 129, 0.12);
    border-color: rgba(16, 185, 129, 0.45);
  }
  .exp-ico {
    width: 40px;
    height: 40px;
    border-radius: 11px;
    background: rgba(16, 185, 129, 0.18);
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
  }
  .exp-ico.plain {
    background: var(--surface-elevated);
    color: var(--text);
  }
  .lang-sel {
    padding: 6px 10px;
    border-radius: 10px;
    border: 1px solid var(--border);
    background: var(--surface);
    color: var(--text);
    font-size: 13px;
  }
  .ocr-box {
    width: 100%;
    min-height: 180px;
    padding: 12px;
    border-radius: 12px;
    border: 1px solid var(--border);
    background: var(--surface);
    color: var(--text);
    font-size: 14px;
    line-height: 1.5;
    resize: none;
  }
</style>
