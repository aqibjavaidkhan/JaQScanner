import { DEFAULT_SETTINGS, type AppSettings, type Folder, type ScanDoc } from './types';

const DB_NAME = 'jaqscanner-db';
const DB_VERSION = 1;

function openDb(): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    const req = indexedDB.open(DB_NAME, DB_VERSION);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains('docs')) db.createObjectStore('docs', { keyPath: 'id' });
      if (!db.objectStoreNames.contains('folders')) db.createObjectStore('folders', { keyPath: 'id' });
      if (!db.objectStoreNames.contains('meta')) db.createObjectStore('meta', { keyPath: 'key' });
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  });
}

function reqToPromise<T>(req: IDBRequest<T>): Promise<T> {
  return new Promise((resolve, reject) => {
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  });
}

export async function loadAllData(): Promise<{ docs: ScanDoc[]; folders: Folder[]; settings: AppSettings }> {
  const db = await openDb();
  const tx = db.transaction(['docs', 'folders', 'meta'], 'readonly');
  const docs = (await reqToPromise(tx.objectStore('docs').getAll())) as ScanDoc[];
  const folders = (await reqToPromise(tx.objectStore('folders').getAll())) as Folder[];
  const settingsRow = (await reqToPromise(tx.objectStore('meta').get('settings'))) as { key: string; value: AppSettings } | undefined;
  docs.sort((a, b) => b.updatedAt - a.updatedAt);
  folders.sort((a, b) => a.name.localeCompare(b.name));
  return {
    docs,
    folders,
    settings: { ...DEFAULT_SETTINGS, ...(settingsRow?.value || {}) },
  };
}

export async function saveDoc(doc: ScanDoc): Promise<void> {
  const db = await openDb();
  const tx = db.transaction('docs', 'readwrite');
  await reqToPromise(tx.objectStore('docs').put(JSON.parse(JSON.stringify(doc))));
}

export async function deleteDoc(id: string): Promise<void> {
  const db = await openDb();
  const tx = db.transaction('docs', 'readwrite');
  await reqToPromise(tx.objectStore('docs').delete(id));
}

export async function saveFolder(folder: Folder): Promise<void> {
  const db = await openDb();
  const tx = db.transaction('folders', 'readwrite');
  await reqToPromise(tx.objectStore('folders').put(JSON.parse(JSON.stringify(folder))));
}

export async function deleteFolder(id: string): Promise<void> {
  const db = await openDb();
  const tx = db.transaction(['folders', 'docs'], 'readwrite');
  await reqToPromise(tx.objectStore('folders').delete(id));
  const docs = (await reqToPromise(tx.objectStore('docs').getAll())) as ScanDoc[];
  for (const d of docs) {
    if (d.folderId === id) {
      d.folderId = null;
      await reqToPromise(tx.objectStore('docs').put(d));
    }
  }
}

export async function saveSettings(settings: AppSettings): Promise<void> {
  const db = await openDb();
  const tx = db.transaction('meta', 'readwrite');
  await reqToPromise(tx.objectStore('meta').put({ key: 'settings', value: JSON.parse(JSON.stringify(settings)) }));
}

export async function createBackupBlob(): Promise<{ blob: Blob; fileName: string; docsCount: number; pagesCount: number }> {
  const data = await loadAllData();
  const payload = {
    app: 'JaQScanner',
    formatVersion: 1,
    exportedAt: new Date().toISOString(),
    ...data,
  };
  const date = new Date().toISOString().slice(0, 10);
  const blob = new Blob([JSON.stringify(payload)], { type: 'application/json' });
  const pagesCount = data.docs.reduce((sum, d) => sum + d.pages.length, 0);
  return {
    blob,
    fileName: `JaQScanner-Backup-${date}.jaqbackup.json`,
    docsCount: data.docs.length,
    pagesCount,
  };
}

export async function restoreFromBackupFile(file: File): Promise<{ docsCount: number; foldersCount: number; pagesCount: number }> {
  const text = await file.text();
  const parsed = JSON.parse(text);
  if (!parsed || !Array.isArray(parsed.docs)) {
    throw new Error('This file is not a valid JaQScanner backup.');
  }
  const db = await openDb();
  const tx = db.transaction(['docs', 'folders', 'meta'], 'readwrite');
  for (const folder of parsed.folders || []) {
    await reqToPromise(tx.objectStore('folders').put(folder));
  }
  let pagesCount = 0;
  for (const doc of parsed.docs || []) {
    pagesCount += Array.isArray(doc.pages) ? doc.pages.length : 0;
    await reqToPromise(tx.objectStore('docs').put(doc));
  }
  if (parsed.settings) {
    await reqToPromise(tx.objectStore('meta').put({ key: 'settings', value: { ...DEFAULT_SETTINGS, ...parsed.settings } }));
  }
  return {
    docsCount: (parsed.docs || []).length,
    foldersCount: (parsed.folders || []).length,
    pagesCount,
  };
}

export function estimateDocSize(doc: ScanDoc): string {
  const bytes = doc.pages.reduce((sum, p) => sum + Math.round((p.processedDataUrl.length * 3) / 4), 0);
  if (bytes < 1024 * 1024) return `${Math.max(1, Math.round(bytes / 1024))} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

export function formatRelativeDate(ts: number): string {
  const diff = Date.now() - ts;
  if (diff < 60_000) return 'Just now';
  if (diff < 3_600_000) return `${Math.floor(diff / 60_000)}m ago`;
  if (diff < 86_400_000) return `${Math.floor(diff / 3_600_000)}h ago`;
  const d = new Date(ts);
  return d.toLocaleDateString(undefined, { month: 'short', day: 'numeric' });
}

export function uid(): string {
  return crypto.randomUUID ? crypto.randomUUID() : `${Date.now()}-${Math.random().toString(36).slice(2, 9)}`;
}
