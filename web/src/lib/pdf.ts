import type { PageSizeMode, ScanDoc } from './types';

function dataUrlToBytes(dataUrl: string): Uint8Array {
  const base64 = dataUrl.split(',')[1] || '';
  const binary = atob(base64);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

function getJpegDimensions(bytes: Uint8Array): { width: number; height: number } {
  let i = 2;
  while (i + 9 < bytes.length) {
    if (bytes[i] !== 0xff) {
      i++;
      continue;
    }
    const marker = bytes[i + 1];
    if (marker >= 0xc0 && marker <= 0xc3) {
      const height = (bytes[i + 5] << 8) | bytes[i + 6];
      const width = (bytes[i + 7] << 8) | bytes[i + 8];
      return { width, height };
    }
    const len = (bytes[i + 2] << 8) | bytes[i + 3];
    if (len <= 0) break;
    i += 2 + len;
  }
  return { width: 1200, height: 1600 };
}

function pageDimensionsPt(imgW: number, imgH: number, mode: PageSizeMode): { pw: number; ph: number; dw: number; dh: number; dx: number; dy: number } {
  if (mode === 'Fit') {
    const scale = 595.28 / Math.max(imgW, 1);
    const pw = 595.28;
    const ph = imgH * scale;
    return { pw, ph, dw: pw, dh: ph, dx: 0, dy: 0 };
  }
  const baseW = mode === 'Letter' ? 612 : 595.28;
  const baseH = mode === 'Letter' ? 792 : 841.89;
  const landscape = imgW > imgH;
  const pw = landscape ? baseH : baseW;
  const ph = landscape ? baseW : baseH;
  const margin = 18;
  const availW = pw - margin * 2;
  const availH = ph - margin * 2;
  const ratio = Math.min(availW / imgW, availH / imgH);
  const dw = imgW * ratio;
  const dh = imgH * ratio;
  return { pw, ph, dw, dh, dx: (pw - dw) / 2, dy: (ph - dh) / 2 };
}

/**
 * Generates a clean, zero-watermark, spec-compliant multi-page PDF directly from JPEG pages.
 * Runs synchronously in memory with zero external dependencies.
 */
export function buildPdfBlob(doc: ScanDoc, pageSize: PageSizeMode = 'A4'): Blob {
  const enc = new TextEncoder();
  const chunks: Uint8Array[] = [];
  const offsets: number[] = [0]; // obj 0 unused
  let cursor = 0;

  const pushBytes = (b: Uint8Array) => {
    chunks.push(b);
    cursor += b.length;
  };
  const pushStr = (s: string) => pushBytes(enc.encode(s));

  const startObj = (id: number) => {
    offsets[id] = cursor;
    pushStr(`${id} 0 obj\n`);
  };
  const endObj = () => pushStr('\nendobj\n');

  pushStr('%PDF-1.4\n%\xE2\xE3\xCF\xD3\n');

  const pageIds: number[] = [];
  let nextId = 3; // 1 = Catalog, 2 = Pages

  const pagesMeta = doc.pages.map((p) => {
    const bytes = dataUrlToBytes(p.processedDataUrl);
    const dim = getJpegDimensions(bytes);
    const imgId = nextId++;
    const contentId = nextId++;
    const pageId = nextId++;
    pageIds.push(pageId);
    return { bytes, dim, imgId, contentId, pageId };
  });

  startObj(1);
  pushStr('<< /Type /Catalog /Pages 2 0 R >>');
  endObj();

  startObj(2);
  pushStr(`<< /Type /Pages /Kids [${pageIds.map((id) => `${id} 0 R`).join(' ')}] /Count ${pageIds.length} >>`);
  endObj();

  for (let i = 0; i < pagesMeta.length; i++) {
    const m = pagesMeta[i];
    const layout = pageDimensionsPt(m.dim.width, m.dim.height, pageSize);

    // JPEG Image XObject
    startObj(m.imgId);
    pushStr(
      `<< /Type /XObject /Subtype /Image /Width ${m.dim.width} /Height ${m.dim.height} /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${m.bytes.length} >>\nstream\n`,
    );
    pushBytes(m.bytes);
    pushStr('\nendstream');
    endObj();

    // Content stream
    const stream = `q\n${layout.dw.toFixed(2)} 0 0 ${layout.dh.toFixed(2)} ${layout.dx.toFixed(2)} ${layout.dy.toFixed(2)} cm\n/Im${i} Do\nQ\n`;
    startObj(m.contentId);
    pushStr(`<< /Length ${stream.length} >>\nstream\n${stream}endstream`);
    endObj();

    // Page dict
    startObj(m.pageId);
    pushStr(
      `<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${layout.pw.toFixed(2)} ${layout.ph.toFixed(2)}] /Resources << /XObject << /Im${i} ${m.imgId} 0 R >> >> /Contents ${m.contentId} 0 R >>`,
    );
    endObj();
  }

  // Info dict
  const infoId = nextId++;
  const safeTitle = doc.title.replace(/[()\\]/g, ' ');
  startObj(infoId);
  pushStr(`<< /Title (${safeTitle}) /Producer (JaQScanner) >>`);
  endObj();

  // xref table
  const xrefPos = cursor;
  pushStr(`xref\n0 ${nextId}\n`);
  pushStr('0000000000 65535 f \n');
  for (let id = 1; id < nextId; id++) {
    pushStr(`${String(offsets[id] || 0).padStart(10, '0')} 00000 n \n`);
  }
  pushStr(`trailer\n<< /Size ${nextId} /Root 1 0 R /Info ${infoId} 0 R >>\nstartxref\n${xrefPos}\n%%EOF\n`);

  return new Blob(chunks as BlobPart[], { type: 'application/pdf' });
}

export function sanitizeFileName(name: string): string {
  return name.replace(/[<>:"/\\|?*\x00-\x1f]/g, '_').trim() || 'JaQScanner_Scan';
}

export async function shareOrDownloadBlob(blob: Blob, fileName: string, title = 'JaQScanner'): Promise<'shared' | 'downloaded'> {
  const file = new File([blob], fileName, { type: blob.type });
  if (typeof navigator.canShare === 'function' && navigator.canShare({ files: [file] })) {
    try {
      await navigator.share({ files: [file], title });
      return 'shared';
    } catch (err: any) {
      if (err?.name === 'AbortError') return 'shared';
    }
  }
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = fileName;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1500);
  return 'downloaded';
}
