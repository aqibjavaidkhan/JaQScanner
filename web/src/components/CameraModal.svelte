<script lang="ts">
  import { onMount, onDestroy } from 'svelte';

  let { onCapture, onPickFiles, onClose }: {
    onCapture: (dataUrl: string) => void;
    onPickFiles: () => void;
    onClose: () => void;
  } = $props();

  let videoEl: HTMLVideoElement | undefined = $state();
  let stream: MediaStream | null = null;
  let errorMsg = $state('');
  let showGrid = $state(true);
  let ready = $state(false);
  let flash = $state(false);

  onMount(async () => {
    try {
      stream = await navigator.mediaDevices.getUserMedia({
        video: {
          facingMode: { ideal: 'environment' },
          width: { ideal: 1920 },
          height: { ideal: 1080 },
        },
        audio: false,
      });
      if (videoEl) {
        videoEl.srcObject = stream;
        await videoEl.play();
        ready = true;
      }
    } catch {
      errorMsg = 'Camera unavailable in this browser context. Use Gallery or System Camera below.';
    }
  });

  onDestroy(() => {
    stream?.getTracks().forEach((t) => t.stop());
  });

  function captureFrame() {
    if (!videoEl || !ready) return;
    flash = true;
    setTimeout(() => (flash = false), 140);
    const canvas = document.createElement('canvas');
    canvas.width = videoEl.videoWidth || 1280;
    canvas.height = videoEl.videoHeight || 1700;
    canvas.getContext('2d')!.drawImage(videoEl, 0, 0, canvas.width, canvas.height);
    stream?.getTracks().forEach((t) => t.stop());
    onCapture(canvas.toDataURL('image/jpeg', 0.92));
  }
</script>

<div class="full-overlay">
  <div class="cam-top">
    <button class="icon-circle" onclick={onClose} aria-label="Close">
      <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><path d="M18 6L6 18M6 6l12 12"/></svg>
    </button>
    <span class="cam-title">Scan Document</span>
    <button class="icon-circle" class:active={showGrid} onclick={() => (showGrid = !showGrid)} aria-label="Toggle grid">
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><rect x="3" y="3" width="18" height="18" rx="2"/><path d="M3 9h18M3 15h18M9 3v18M15 3v18"/></svg>
    </button>
  </div>

  <div class="cam-stage">
    {#if errorMsg}
      <div class="cam-fallback">
        <div class="fallback-icon">
          <svg width="36" height="36" viewBox="0 0 24 24" fill="none" stroke="#10B981" stroke-width="1.8"><path d="M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z"/><circle cx="12" cy="13" r="4"/></svg>
        </div>
        <p>{errorMsg}</p>
        <button class="btn-primary" onclick={onPickFiles}>Take Photo / Choose Image</button>
      </div>
    {:else}
      <!-- svelte-ignore a11y_media_has_caption -->
      <video bind:this={videoEl} playsinline autoplay muted class="cam-video"></video>
      {#if showGrid}
        <div class="guide-frame">
          <span class="corner tl"></span>
          <span class="corner tr"></span>
          <span class="corner bl"></span>
          <span class="corner br"></span>
        </div>
      {/if}
      {#if flash}<div class="shutter-flash"></div>{/if}
    {/if}
  </div>

  <div class="cam-bottom">
    <button class="cam-side-btn" onclick={onPickFiles}>
      <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><rect x="3" y="3" width="18" height="18" rx="3"/><circle cx="8.5" cy="8.5" r="1.5"/><path d="M21 15l-5-5L5 21"/></svg>
      <span>Import</span>
    </button>

    <button class="shutter-btn" onclick={captureFrame} disabled={!ready} aria-label="Capture photo">
      <span class="shutter-inner"></span>
    </button>

    <button class="cam-side-btn" onclick={onClose}>
      <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M18 6L6 18M6 6l12 12"/></svg>
      <span>Cancel</span>
    </button>
  </div>
</div>

<style>
  .cam-top {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: calc(var(--safe-top) + 12px) 16px 12px;
    background: rgba(7, 15, 13, 0.9);
  }
  .cam-title {
    font-size: 16px;
    font-weight: 600;
  }
  .icon-circle {
    width: 38px;
    height: 38px;
    border-radius: 50%;
    background: rgba(255, 255, 255, 0.08);
    display: flex;
    align-items: center;
    justify-content: center;
    color: #fff;
  }
  .icon-circle.active {
    background: rgba(16, 185, 129, 0.25);
    color: #34d399;
  }
  .cam-stage {
    flex: 1;
    position: relative;
    overflow: hidden;
    background: #000;
    display: flex;
    align-items: center;
    justify-content: center;
  }
  .cam-video {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
  .guide-frame {
    position: absolute;
    inset: 10% 8%;
    pointer-events: none;
    border: 1px dashed rgba(52, 211, 153, 0.4);
    border-radius: 10px;
  }
  .corner {
    position: absolute;
    width: 28px;
    height: 28px;
    border-color: #34d399;
    border-style: solid;
    border-width: 0;
  }
  .tl { top: -2px; left: -2px; border-top-width: 3.5px; border-left-width: 3.5px; border-top-left-radius: 10px; }
  .tr { top: -2px; right: -2px; border-top-width: 3.5px; border-right-width: 3.5px; border-top-right-radius: 10px; }
  .bl { bottom: -2px; left: -2px; border-bottom-width: 3.5px; border-left-width: 3.5px; border-bottom-left-radius: 10px; }
  .br { bottom: -2px; right: -2px; border-bottom-width: 3.5px; border-right-width: 3.5px; border-bottom-right-radius: 10px; }
  .shutter-flash {
    position: absolute;
    inset: 0;
    background: #fff;
    opacity: 0.7;
    pointer-events: none;
  }
  .cam-fallback {
    padding: 28px;
    text-align: center;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 14px;
    color: #bccec8;
  }
  .fallback-icon {
    width: 72px;
    height: 72px;
    border-radius: 20px;
    background: rgba(16, 185, 129, 0.14);
    display: flex;
    align-items: center;
    justify-content: center;
  }
  .cam-bottom {
    display: flex;
    align-items: center;
    justify-content: space-around;
    padding: 20px 18px calc(var(--safe-bottom) + 22px);
    background: rgba(7, 15, 13, 0.96);
  }
  .cam-side-btn {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 5px;
    font-size: 11px;
    color: #bccec8;
    min-width: 60px;
  }
  .shutter-btn {
    width: 72px;
    height: 72px;
    border-radius: 50%;
    border: 4px solid #ffffff;
    display: flex;
    align-items: center;
    justify-content: center;
    background: transparent;
  }
  .shutter-btn:disabled {
    opacity: 0.4;
  }
  .shutter-inner {
    width: 56px;
    height: 56px;
    border-radius: 50%;
    background: #10b981;
  }
</style>
