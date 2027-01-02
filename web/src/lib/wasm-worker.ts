interface WasmExports {
  memory: WebAssembly.Memory;
  alloc(len: number): number;
  dealloc(ptr: number, len: number): void;
  detect_edges(rgbaPtr: number, width: number, height: number, outPtr: number): void;
  warp_perspective(
    srcPtr: number,
    srcW: number,
    srcH: number,
    cornersPtr: number,
    dstPtr: number,
    dstW: number,
    dstH: number,
  ): void;
  apply_filter(
    rgbaPtr: number,
    width: number,
    height: number,
    filterId: number,
    brightness: number,
    contrast: number,
  ): void;
}

let wasmPromise: Promise<WasmExports> | null = null;

function loadWasm(wasmUrl: string): Promise<WasmExports> {
  if (!wasmPromise) {
    wasmPromise = (async () => {
      const response = await fetch(wasmUrl);
      const bytes = await response.arrayBuffer();
      const { instance } = await WebAssembly.instantiate(bytes, {});
      return instance.exports as unknown as WasmExports;
    })();
  }
  return wasmPromise;
}

self.onmessage = async (event: MessageEvent) => {
  const msg = event.data;
  try {
    const wasm = await loadWasm(msg.wasmUrl);

    if (msg.type === 'init') {
      self.postMessage({ id: msg.id, ok: true });
      return;
    }

    if (msg.type === 'detect') {
      const src = new Uint8ClampedArray(msg.buffer);
      const ptr = wasm.alloc(src.byteLength);
      const outPtr = wasm.alloc(8 * 4);
      try {
        new Uint8Array(wasm.memory.buffer, ptr, src.byteLength).set(src);
        wasm.detect_edges(ptr, msg.width, msg.height, outPtr);
        const corners = Array.from(new Float32Array(wasm.memory.buffer, outPtr, 8));
        self.postMessage({ id: msg.id, ok: true, corners });
      } finally {
        wasm.dealloc(ptr, src.byteLength);
        wasm.dealloc(outPtr, 8 * 4);
      }
      return;
    }

    if (msg.type === 'warp_and_filter') {
      const src = new Uint8ClampedArray(msg.buffer);
      const srcLen = src.byteLength;
      const dstLen = msg.dstWidth * msg.dstHeight * 4;
      const srcPtr = wasm.alloc(srcLen);
      const dstPtr = wasm.alloc(dstLen);
      const cornersPtr = wasm.alloc(8 * 4);
      try {
        new Uint8Array(wasm.memory.buffer, srcPtr, srcLen).set(src);
        new Float32Array(wasm.memory.buffer, cornersPtr, 8).set(msg.corners);
        wasm.warp_perspective(srcPtr, msg.srcWidth, msg.srcHeight, cornersPtr, dstPtr, msg.dstWidth, msg.dstHeight);
        wasm.apply_filter(dstPtr, msg.dstWidth, msg.dstHeight, msg.filterId, msg.brightness, msg.contrast);
        const result = new Uint8ClampedArray(dstLen);
        result.set(new Uint8Array(wasm.memory.buffer, dstPtr, dstLen));
        (self as unknown as Worker).postMessage(
          { id: msg.id, ok: true, buffer: result.buffer, width: msg.dstWidth, height: msg.dstHeight },
          [result.buffer],
        );
      } finally {
        wasm.dealloc(srcPtr, srcLen);
        wasm.dealloc(dstPtr, dstLen);
        wasm.dealloc(cornersPtr, 8 * 4);
      }
      return;
    }

    if (msg.type === 'filter') {
      const buf = new Uint8ClampedArray(msg.buffer);
      const ptr = wasm.alloc(buf.byteLength);
      try {
        new Uint8Array(wasm.memory.buffer, ptr, buf.byteLength).set(buf);
        wasm.apply_filter(ptr, msg.width, msg.height, msg.filterId, msg.brightness, msg.contrast);
        const result = new Uint8ClampedArray(buf.byteLength);
        result.set(new Uint8Array(wasm.memory.buffer, ptr, buf.byteLength));
        (self as unknown as Worker).postMessage(
          { id: msg.id, ok: true, buffer: result.buffer, width: msg.width, height: msg.height },
          [result.buffer],
        );
      } finally {
        wasm.dealloc(ptr, buf.byteLength);
      }
      return;
    }
  } catch (err) {
    self.postMessage({ id: msg.id, ok: false, error: String(err) });
  }
};
