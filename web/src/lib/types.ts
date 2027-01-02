export type FilterId = 0 | 1 | 2 | 3 | 4 | 5;

export interface FilterInfo {
  id: FilterId;
  name: string;
  short: string;
}

export const FILTERS: FilterInfo[] = [
  { id: 1, name: 'Magic Pro', short: 'Magic' },
  { id: 2, name: 'No Shadow', short: 'Shadow' },
  { id: 3, name: 'B&W Crisp', short: 'B&W' },
  { id: 4, name: 'Grayscale', short: 'Gray' },
  { id: 5, name: 'High Contrast', short: 'Vivid' },
  { id: 0, name: 'Original', short: 'Orig' },
];

export type Point = [number, number];
export type Quad = [Point, Point, Point, Point]; // TL, TR, BR, BL normalized 0..1

export interface ScanPage {
  id: string;
  originalDataUrl: string;
  processedDataUrl: string;
  thumbnailDataUrl: string;
  width: number;
  height: number;
  quad: Quad;
  rotation: number;
  filter: FilterId;
  brightness: number;
  contrast: number;
  ocrText?: string;
}

export interface ScanDoc {
  id: string;
  title: string;
  folderId: string | null;
  createdAt: number;
  updatedAt: number;
  pages: ScanPage[];
}

export interface Folder {
  id: string;
  name: string;
  createdAt: number;
}

export type PageSizeMode = 'A4' | 'Letter' | 'Fit';
export type PdfQualityMode = 'High' | 'Medium' | 'Compact';
export type ThemeMode = 'dark' | 'light' | 'system';

export interface AppSettings {
  autoCrop: boolean;
  defaultFilter: FilterId;
  pageSize: PageSizeMode;
  quality: PdfQualityMode;
  theme: ThemeMode;
}

export const DEFAULT_SETTINGS: AppSettings = {
  autoCrop: true,
  defaultFilter: 1,
  pageSize: 'A4',
  quality: 'High',
  theme: 'dark',
};

export const APP_VERSION = '1.1.0';
export const GITHUB_REPO = 'aqibjavaidkhan/JaQScanner';
export const REPO_URL = `https://github.com/${GITHUB_REPO}`;
export const RELEASES_URL = `${REPO_URL}/releases`;
export const RELEASES_API_URL = `https://api.github.com/repos/${GITHUB_REPO}/releases/latest`;
