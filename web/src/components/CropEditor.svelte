<script lang="ts">
  import { detectEdges, rotateDataUrl } from '../lib/scanner';
  import type { Quad } from '../lib/types';

  let {
    imageUrl,
    initialQuad,
    onConfirm,
    onCancel,
  }: {
    imageUrl: string;
    initialQuad: Quad;
    onConfirm: (dataUrl: string, quad: Quad) => void;
    onCancel: () => void;
  } = $props();

  let currentUrl = $state(imageUrl);
  let quad = $state<Quad>(initialQuad.map((p) => [p[0], p[1]]) as Quad);
  let stageEl: HTMLDivElement | undefined = $state();
  let imgRect = $state({ x: 0, y: 0, w: 300, h: 400 });
  let dragging = $state<number | null>(null);
  let busy = $state(false);

  function updateRect(el: HTMLImageElement) {
    const parent = stageEl?.getBoundingClientRect();
    if (!parent || !el.naturalWidth || !el.naturalHeight) return;
    const natRatio = el.naturalWidth / el.naturalHeight;
    const boxRatio = (parent.width - 36) / (parent.height - 36);
    let w = parent.width - 36;
    let h = w / natRatio;
    if (natRatio < boxRatio) {
      h = parent.height - 36;
      w = h * natRatio;
    }
    imgRect = {
      x: (parent.width - w) / 2,
      y: (parent.height - h) / 2,
      w,
      h,
    };
  }

  function handlePointerDown(idx: number, e: PointerEvent) {
    e.preventDefault();
    (e.currentTarget as HTMLElement).setPointerCapture(e.pointerId);
    dragging = idx;
  }

  function handlePointerMove(e: PointerEvent) {
    if (dragging === null || !stageEl) return;
    const box = stageEl.getBoundingClientRect();
    const nx = Math.max(0, Math.min(1, (e.clientX - box.left - imgRect.x) / imgRect.w));
    const ny = Math.max(0, Math.min(1, (e.clientY - box.top - imgRect.y) / imgRect.h));
    quad = quad.map((p, i) => (i === dragging ? [nx, ny] : p)) as Quad;
  }

  function handlePointerUp() {
    dragging = null;
  }

  async function autoDetect() {
    busy = true;
    try {
      quad = await detectEdges(currentUrl);
    } finally {
      busy = false;
    }
  }

  function fullPage() {
    quad = [
      [0.01, 0.01],
      [0.99, 0.01],
      [0.99, 0.99],
      [0.01, 0.99],
    ];
  }

  async function rotate() {
    busy = true;
    try {
      const rot = await rotateDataUrl(currentUrl, 90);
      currentUrl = rot.dataUrl;
      quad = await detectEdges(currentUrl);
    } finally {
      busy = false;
    }
  }

  const polyPoints = $derived(
    quad.map(([x, y]) => `${imgRect.x + x * imgRect.w},${imgRect.y + y * imgRect.h}`).join(' '),
  );
</script>

<div class="full-overlay" onpointermove={handlePointerMove} onpointerup={handlePointerUp}>
  <div class="editor-top">
    <button class="hdr-btn" onclick={onCancel} aria-label="Back">
      <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><path d="M19 12H5M12 19l-7-7 7-7"/></svg>
    </button>
    <span class="hdr-title">Adjust Borders</span>
    <button class="auto-pill" onclick={autoDetect} disabled={busy}>Auto</button>
  </div>

  <div class="hint-strip">Drag the emerald corners to fit the page</div>

  <div class="crop-stage" bind:this={stageEl}>
    <img
      src={currentUrl}
      alt="Scan preview"
      class="crop-img"
      style="left:{imgRect.x}px; top:{imgRect.y}px; width:{imgRect.w}px; height:{imgRect.h}px;"
      onload={(e) => updateRect(e.currentTarget as HTMLImageElement)}
    />
    <svg class="crop-svg">
      <polygon
        points={polyPoints}
        fill="rgba(16, 185, 129, 0.14)"
        stroke="#34d399"
        stroke-width="2.5"
        stroke-linejoin="round"
      />
    </svg>
    {#each quad as pt, i}
      <button
        class="handle"
        class:active={dragging === i}
        style="left:{imgRect.x + pt[0] * imgRect.w}px; top:{imgRect.y + pt[1] * imgRect.h}px;"
        onpointerdown={(e) => handlePointerDown(i, e)}
        aria-label="Corner handle {i + 1}"
      ></button>
    {/each}
    {#if busy}
      <div class="busy-badge"><span class="spinner"></span></div>
    {/if}
  </div>

  <div class="editor-bottom">
    <button class="tool-btn" onclick={fullPage}>
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9"><rect x="4" y="4" width="16" height="16" rx="2"/></svg>
      <span>Full</span>
    </button>
    <button class="tool-btn" onclick={rotate} disabled={busy}>
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9"><path d="M21 2v6h-6"/><path d="M21 13a9 9 0 1 1-3-7.7L21 8"/></svg>
      <span>Rotate</span>
    </button>
    <button class="btn-primary next-btn" onclick={() => onConfirm(currentUrl, quad)} disabled={busy}>
      Enhance
      <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4"><path d="M5 12h14M12 5l7 7-7 7"/></svg>
    </button>
  </div>
</div>

<style>
  .editor-top {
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
  .auto-pill {
    padding: 7px 14px;
    border-radius: 999px;
    background: rgba(16, 185, 129, 0.18);
    border: 1px solid rgba(52, 211, 153, 0.45);
    color: #34d399;
    font-size: 13px;
    font-weight: 600;
  }
  .hint-strip {
    text-align: center;
    font-size: 12px;
    color: #8ba89e;
    padding: 6px 12px;
    background: #131d1a;
    border-bottom: 1px solid #1f2e2a;
  }
  .crop-stage {
    flex: 1;
    position: relative;
    overflow: hidden;
    background: #070d0b;
    touch-action: none;
  }
  .crop-img {
    position: absolute;
    pointer-events: none;
    object-fit: contain;
    border-radius: 4px;
  }
  .crop-svg {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    pointer-events: none;
  }
  .handle {
    position: absolute;
    width: 34px;
    height: 34px;
    margin: -17px 0 0 -17px;
    border-radius: 50%;
    background: rgba(16, 185, 129, 0.25);
    border: 3px solid #34d399;
    box-shadow: 0 0 0 2px rgba(0, 0, 0, 0.55);
    touch-action: none;
  }
  .handle::after {
    content: '';
    position: absolute;
    inset: 8px;
    border-radius: 50%;
    background: #ffffff;
  }
  .handle.active {
    transform: scale(1.22);
    border-color: #ffffff;
  }
  .busy-badge {
    position: absolute;
    inset: 0;
    background: rgba(0, 0, 0, 0.35);
    display: flex;
    align-items: center;
    justify-content: center;
  }
  .editor-bottom {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 14px 16px calc(var(--safe-bottom) + 16px);
    background: #0d1412;
    border-top: 1px solid #1f2e2a;
  }
  .tool-btn {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 4px;
    min-width: 58px;
    color: #bccec8;
    font-size: 11px;
  }
  .next-btn {
    flex: 1;
    border-radius: 999px;
    padding: 13px 18px;
  }
</style>
