<script lang="ts">
  import { onMount } from 'svelte';
  import { applyFilter, makeThumbnail, qualityToJpeg, qualityToMaxDim } from '../lib/scanner';
  import { FILTERS, type FilterId, type PdfQualityMode } from '../lib/types';

  let {
    warpedUrl,
    defaultFilter,
    quality,
    onSave,
    onBack,
  }: {
    warpedUrl: string;
    defaultFilter: FilterId;
    quality: PdfQualityMode;
    onSave: (processedUrl: string, thumbUrl: string, filter: FilterId, brightness: number, contrast: number, addMore: boolean) => void;
    onBack: () => void;
  } = $props();

  let selectedFilter = $state<FilterId>(defaultFilter);
  let brightness = $state(0);
  let contrast = $state(0);
  let previewUrl = $state(warpedUrl);
  let thumbs = $state<Record<number, string>>({});
  let busy = $state(false);
  let showTone = $state(false);
  let renderSeq = 0;

  async function renderPreview() {
    const mySeq = ++renderSeq;
    busy = true;
    try {
      const res = await applyFilter(warpedUrl, selectedFilter, brightness, contrast, 1280, 0.86);
      if (mySeq === renderSeq) previewUrl = res.dataUrl;
    } finally {
      if (mySeq === renderSeq) busy = false;
    }
  }

  onMount(async () => {
    await renderPreview();
    // Build crisp filter thumbnails off-thread in Rust/WASM
    const small = await makeThumbnail(warpedUrl, 160);
    for (const f of FILTERS) {
      const r = await applyFilter(small, f.id, 0, 0, 160, 0.72);
      thumbs = { ...thumbs, [f.id]: r.dataUrl };
    }
  });

  async function pickFilter(id: FilterId) {
    selectedFilter = id;
    await renderPreview();
  }

  async function commit(addMore: boolean) {
    busy = true;
    try {
      const full = await applyFilter(warpedUrl, selectedFilter, brightness, contrast, qualityToMaxDim(quality), qualityToJpeg(quality));
      const thumb = await makeThumbnail(full.dataUrl, 300);
      onSave(full.dataUrl, thumb, selectedFilter, brightness, contrast, addMore);
    } finally {
      busy = false;
    }
  }
</script>

<div class="full-overlay">
  <div class="enh-top">
    <button class="hdr-btn" onclick={onBack} aria-label="Back">
      <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><path d="M19 12H5M12 19l-7-7 7-7"/></svg>
    </button>
    <span class="hdr-title">Enhance Page</span>
    <button class="tone-btn" class:active={showTone} onclick={() => (showTone = !showTone)}>Tone</button>
  </div>

  <div class="enh-stage">
    <img src={previewUrl} alt="Filtered scan" class="enh-img" />
    {#if busy}
      <div class="enh-busy"><span class="spinner"></span></div>
    {/if}
    <span class="filter-chip">{FILTERS.find((f) => f.id === selectedFilter)?.name} • WASM</span>
  </div>

  {#if showTone}
    <div class="tone-panel">
      <label class="tone-row">
        <span>Brightness <strong>{brightness > 0 ? `+${brightness}` : brightness}</strong></span>
        <input class="slider" type="range" min="-60" max="60" bind:value={brightness} onchange={renderPreview} />
      </label>
      <label class="tone-row">
        <span>Contrast <strong>{contrast > 0 ? `+${contrast}` : contrast}</strong></span>
        <input class="slider" type="range" min="-60" max="80" bind:value={contrast} onchange={renderPreview} />
      </label>
    </div>
  {/if}

  <div class="filter-strip">
    {#each FILTERS as f}
      <button class="filter-card" class:selected={selectedFilter === f.id} onclick={() => pickFilter(f.id)}>
        {#if thumbs[f.id]}
          <img src={thumbs[f.id]} alt={f.name} />
        {:else}
          <div class="thumb-skel"></div>
        {/if}
        <span>{f.short}</span>
      </button>
    {/each}
  </div>

  <div class="enh-bottom">
    <button class="btn-secondary" onclick={() => commit(true)} disabled={busy}>+ Add Page</button>
    <button class="btn-primary save-btn" onclick={() => commit(false)} disabled={busy}>
      <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4"><path d="M20 6L9 17l-5-5"/></svg>
      Save PDF
    </button>
  </div>
</div>

<style>
  .enh-top {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: calc(var(--safe-top) + 12px) 16px 10px;
    background: #0d1412;
  }
  .hdr-btn {
    width: 38px;
    height: 38px;
    border-radius: 50%;
    background: rgba(255, 255, 255, 0.08);
    display: flex;
    align-items: center;
    justify-content: center;
  }
  .hdr-title {
    font-size: 16px;
    font-weight: 600;
  }
  .tone-btn {
    padding: 7px 14px;
    border-radius: 999px;
    background: rgba(255, 255, 255, 0.08);
    font-size: 13px;
    font-weight: 600;
  }
  .tone-btn.active {
    background: rgba(16, 185, 129, 0.22);
    color: #34d399;
  }
  .enh-stage {
    flex: 1;
    position: relative;
    display: flex;
    align-items: center;
    justify-content: center;
    padding: 18px;
    background: #070d0b;
    overflow: hidden;
  }
  .enh-img {
    max-width: 100%;
    max-height: 100%;
    object-fit: contain;
    border-radius: 8px;
    box-shadow: 0 18px 40px rgba(0, 0, 0, 0.5);
  }
  .enh-busy {
    position: absolute;
    inset: 0;
    background: rgba(0, 0, 0, 0.28);
    display: flex;
    align-items: center;
    justify-content: center;
  }
  .filter-chip {
    position: absolute;
    top: 14px;
    right: 16px;
    padding: 5px 11px;
    border-radius: 999px;
    background: rgba(5, 150, 105, 0.9);
    color: #fff;
    font-size: 11px;
    font-weight: 600;
  }
  .tone-panel {
    padding: 10px 18px 4px;
    background: #131d1a;
    border-top: 1px solid #1f2e2a;
    display: flex;
    flex-direction: column;
    gap: 10px;
  }
  .tone-row {
    display: flex;
    flex-direction: column;
    gap: 6px;
    font-size: 12px;
    color: #bccec8;
  }
  .tone-row strong {
    color: #34d399;
  }
  .filter-strip {
    display: flex;
    gap: 10px;
    overflow-x: auto;
    padding: 12px 16px;
    background: #0d1412;
    border-top: 1px solid #1f2e2a;
  }
  .filter-strip::-webkit-scrollbar {
    display: none;
  }
  .filter-card {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 5px;
    flex-shrink: 0;
    font-size: 11px;
    color: #8ba89e;
  }
  .filter-card img,
  .thumb-skel {
    width: 54px;
    height: 68px;
    border-radius: 8px;
    object-fit: cover;
    border: 2px solid transparent;
    background: #1f2e2a;
  }
  .filter-card.selected img {
    border-color: #10b981;
  }
  .filter-card.selected {
    color: #34d399;
    font-weight: 600;
  }
  .enh-bottom {
    display: flex;
    gap: 10px;
    padding: 12px 16px calc(var(--safe-bottom) + 16px);
    background: #0d1412;
    border-top: 1px solid #1f2e2a;
  }
  .save-btn {
    flex: 1;
    border-radius: 999px;
  }
</style>
