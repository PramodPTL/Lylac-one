import api from '@/lib/api';
import type { Configs, ReadableContentBox, ReadableContentPage, ReadableEntityList } from '@/types/api';

// GET /api/v1/content/boxes  (banners / promos): ReadableEntityList<ReadableContentBox>
export async function listContentBoxes(): Promise<ReadableContentBox[]> {
  try {
    const { data } = await api.get<ReadableEntityList<ReadableContentBox>>('/api/v1/content/boxes');
    return data?.items || [];
  } catch {
    return [];
  }
}

// GET /api/v1/config  (public store config)
export async function getConfig(): Promise<Configs | null> {
  try { const { data } = await api.get<Configs>('/api/v1/config'); return data; } catch { return null; }
}

// GET /api/v1/content/pages  (privacy, tos, about): ReadableEntityList<ReadableContentPage>
export async function listContentPages(): Promise<ReadableContentPage[]> {
  try {
    const { data } = await api.get<ReadableEntityList<ReadableContentPage>>('/api/v1/content/pages');
    return data?.items || [];
  } catch {
    return [];
  }
}
