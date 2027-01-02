import type { FilterId, PdfQualityMode, Quad } from './types';

let worker: Worker | null = null;
let seq = 0;
const pending = new Map<number, { resolve: (v: any) => void; reject: (e: unknown) => void }>();

function getWasmUrl(): string {
  return new URL('./jaq_scanner.wasm', window.location.href).href;
}

function getWorker(): Worker {
  if (!worker) {
    worker = new Worker(new URL('./wasm-worker.ts', import.meta.url), { type: 'module' });
    worker.onmessage = (e) => {
      const { id, ok, error, ...rest } = e.data;
      const entry = pending.get(id);
      if (!entry) return;
      pending.delete(id);
      if (ok) entry.resolve(rest);
      else entry.reject(new Error(error || 'WASM error'));
    };
    worker.onerror = (e) => {
      console.error('WASM worker error:', e);
    };
  }
  return worker;
}

function callWorker(payload: Record<string, unknown>, transfer: Transferable[] = []): Promise<any> {
  const id = ++seq;
  return new Promise((resolve, reject) => {
    pending.set(id, { resolve, reject });
    getWorker().postMessage({ ...payload, id, wasmUrl: getWasmUrl() }, transfer);
  });
}

export async function warmUpWasm(): Promise<boolean> {
  try {
    await callWorker({ type: 'init' });
    return true;
  } catch {
    return false;
  }
}

export function loadImageElement(src: string): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.onload = () => resolve(img);
    img.onerror = reject;
    img.src = src;
  });
}

export async function fileToDataUrl(file: Blob, maxDim = 2200): Promise<{ dataUrl: string; width: number; height: number }> {
  const objUrl = URL.createObjectURL(file);
  try {
    const img = await loadImageElement(objUrl);
    const scale = Math.min(1, maxDim / Math.max(img.naturalWidth, img.naturalHeight));
    const width = Math.max(1, Math.round(img.naturalWidth * scale));
    const height = Math.max(1, Math.round(img.naturalHeight * scale));
    const canvas = document.createElement('canvas');
    canvas.width = width;
    canvas.height = height;
    const ctx = canvas.getContext('2d')!;
    ctx.drawImage(img, 0, 0, width, height);
    return { dataUrl: canvas.toDataURL('image/jpeg', 0.92), width, height };
  } finally {
    URL.revokeObjectURL(objUrl);
  }
}

export async function rotateDataUrl(dataUrl: string, degrees = 90): Promise<{ dataUrl: string; width: number; height: number }> {
  const img = await loadImageElement(dataUrl);
  const rad = (degrees * Math.PI) / 180;
  const swap = Math.abs(degrees) % 180 === 90;
  const width = swap ? img.naturalHeight : img.naturalWidth;
  const height = swap ? img.naturalWidth : img.naturalHeight;
  const canvas = document.createElement('canvas');
  canvas.width = width;
  canvas.height = height;
  const ctx = canvas.getContext('2d')!;
  ctx.translate(width / 2, height / 2);
  ctx.rotate(rad);
  ctx.drawImage(img, -img.naturalWidth / 2, -img.naturalHeight / 2);
  return { dataUrl: canvas.toDataURL('image/jpeg', 0.92), width, height };
}

export async function detectEdges(dataUrl: string): Promise<Quad> {
  const img = await loadImageElement(dataUrl);
  const scale = Math.min(1, 520 / Math.max(img.naturalWidth, img.naturalHeight));
  const w = Math.max(32, Math.round(img.naturalWidth * scale));
  const h = Math.max(32, Math.round(img.naturalHeight * scale));
  const canvas = document.createElement('canvas');
  canvas.width = w;
  canvas.height = h;
  const ctx = canvas.getContext('2d')!;
  ctx.drawImage(img, 0, 0, w, h);
  const imgData = ctx.getImageData(0, 0, w, h);
  const res = await callWorker({ type: 'detect', buffer: imgData.data.buffer, width: w, height: h }, [imgData.data.buffer]);
  const c: number[] = res.corners;
  return [
    [c[0], c[1]],
    [c[2], c[3]],
    [c[4], c[5]],
    [c[6], c[7]],
  ];
}

function quadOutputSize(quad: Quad, srcW: number, srcH: number, maxDim: number): { width: number; height: number } {
  const dist = (a: [number, number], b: [number, number]) => Math.hypot((a[0] - b[0]) * srcW, (a[1] - b[1]) * srcH);
  const topW = dist(quad[0], quad[1]);
  const botW = dist(quad[3], quad[2]);
  const leftH = dist(quad[0], quad[3]);
  const rightH = dist(quad[1], quad[2]);
  const rawW = Math.max(topW, botW, 64);
  const rawH = Math.max(leftH, rightH, 64);
  const scale = Math.min(1, maxDim / Math.max(rawW, rawH));
  return {
    width: Math.max(64, Math.round(rawW * scale)),
    height: Math.max(64, Math.round(rawH * scale)),
  };
}

export function qualityToMaxDim(q: PdfQualityMode): number {
  if (q === 'High') return 2000;
  if (q === 'Medium') return 1450;
  return 1000;
}

export function qualityToJpeg(q: PdfQualityMode): number {
  if (q === 'High') return 0.9;
  if (q === 'Medium') return 0.78;
  return 0.62;
}

export async function warpDocument(
  dataUrl: string,
  quad: Quad,
  maxDim = 1800,
): Promise<{ dataUrl: string; width: number; height: number }> {
  const img = await loadImageElement(dataUrl);
  const srcScale = Math.min(1, maxDim / Math.max(img.naturalWidth, img.naturalHeight));
  const sw = Math.max(64, Math.round(img.naturalWidth * srcScale));
  const sh = Math.max(64, Math.round(img.naturalHeight * srcScale));
  const srcCanvas = document.createElement('canvas');
  srcCanvas.width = sw;
  srcCanvas.height = sh;
  const sCtx = srcCanvas.getContext('2d')!;
  sCtx.drawImage(img, 0, 0, sw, sh);
  const imgData = sCtx.getImageData(0, 0, sw, sh);

  const dst = quadOutputSize(quad, sw, sh, maxDim);
  const corners = new Float32Array([
    quad[0][0], quad[0][1],
    quad[1][0], quad[1][1],
    quad[2][0], quad[2][1],
    quad[3][0], quad[3][1],
  ]);

  const res = await callWorker(
    {
      type: 'warp_and_filter',
      buffer: imgData.data.buffer,
      srcWidth: sw,
      srcHeight: sh,
      corners,
      dstWidth: dst.width,
      dstHeight: dst.height,
      filterId: 0,
      brightness: 0,
      contrast: 0,
    },
    [imgData.data.buffer],
  );

  const outCanvas = document.createElement('canvas');
  outCanvas.width = res.width;
  outCanvas.height = res.height;
  outCanvas.getContext('2d')!.putImageData(new ImageData(new Uint8ClampedArray(res.buffer), res.width, res.height), 0, 0);
  return { dataUrl: outCanvas.toDataURL('image/jpeg', 0.92), width: res.width, height: res.height };
}

export async function applyFilter(
  dataUrl: string,
  filterId: FilterId,
  brightness = 0,
  contrast = 0,
  maxDim = 1600,
  jpegQuality = 0.88,
): Promise<{ dataUrl: string; width: number; height: number }> {
  const img = await loadImageElement(dataUrl);
  const scale = Math.min(1, maxDim / Math.max(img.naturalWidth, img.naturalHeight));
  const w = Math.max(32, Math.round(img.naturalWidth * scale));
  const h = Math.max(32, Math.round(img.naturalHeight * scale));
  const canvas = document.createElement('canvas');
  canvas.width = w;
  canvas.height = h;
  const ctx = canvas.getContext('2d')!;
  ctx.drawImage(img, 0, 0, w, h);
  const imgData = ctx.getImageData(0, 0, w, h);

  const res = await callWorker(
    {
      type: 'filter',
      buffer: imgData.data.buffer,
      width: w,
      height: h,
      filterId,
      brightness,
      contrast,
    },
    [imgData.data.buffer],
  );

  ctx.putImageData(new ImageData(new Uint8ClampedArray(res.buffer), res.width, res.height), 0, 0);
  return { dataUrl: canvas.toDataURL('image/jpeg', jpegQuality), width: w, height: h };
}

export async function makeThumbnail(dataUrl: string, maxSide = 300): Promise<string> {
  const img = await loadImageElement(dataUrl);
  const scale = Math.min(1, maxSide / Math.max(img.naturalWidth, img.naturalHeight));
  const w = Math.max(1, Math.round(img.naturalWidth * scale));
  const h = Math.max(1, Math.round(img.naturalHeight * scale));
  const canvas = document.createElement('canvas');
  canvas.width = w;
  canvas.height = h;
  canvas.getContext('2d')!.drawImage(img, 0, 0, w, h);
  return canvas.toDataURL('image/jpeg', 0.72);
}

/** Lazy-loads Tesseract.js from CDN only when user taps Extract Text (keeps PWA tiny). */
export async function runLazyOcr(
  dataUrl: string,
  lang: string,
  onProgress?: (pct: number) => void,
): Promise<string> {
  const mod = await import(/* @vite-ignore */ 'https://cdn.jsdelivr.net/npm/tesseract.js@5/dist/tesseract.esm.min.js');
  const createWorker = mod.createWorker ?? mod.default?.createWorker;
  const ocrWorker = await createWorker(lang, 1, {
    logger: (m: any) => {
      if (m.status === 'recognizing text' && onProgress) {
        onProgress(Math.round((m.progress || 0) * 100));
      }
    },
  });
  try {
    const { data } = await ocrWorker.recognize(dataUrl);
    return (data.text || '').trim();
  } finally {
    await ocrWorker.terminate();
  }
}
