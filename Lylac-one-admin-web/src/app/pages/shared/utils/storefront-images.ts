// Picture rules shared by the home page editor's picker and the category and brand forms
// (storefront plan §12): types, sizes, recommended dimensions and how a saved path is shown.
import { environment } from '../../../../environments/environment';

/** Recommended size per use (storefront plan §12). */
export const IMAGE_USES: Record<string, { width: number; height: number; gif: boolean }> = {
  banner: { width: 1600, height: 600, gif: false },
  bannerPhone: { width: 1080, height: 1080, gif: false },
  hero: { width: 1200, height: 800, gif: true },
  category: { width: 400, height: 400, gif: true },
  brand: { width: 400, height: 200, gif: true },
};

const TYPES = ['image/png', 'image/jpeg', 'image/webp', 'image/gif'];
export const MAX_BYTES = 4 * 1024 * 1024;
export const WARN_BYTES = 1024 * 1024;

/** The path the server serves an uploaded picture at. */
export const imagePath = (store: string, name: string) => `/static/files/${store}/IMAGE/${name}`;

/** A picture's address for showing it here: a saved path gets the API host. */
export const imageSrc = (value: string | null | undefined): string => {
  if (!value) {
    return '';
  }
  return value.startsWith('/') ? new URL(environment.apiUrl).origin + value : value;
};

/**
 * Checks a file before upload: type and size are refused, a size over 1 MB or other dimensions
 * only warn (the server checks type and size; dimensions are checked here only).
 */
export const checkFile = (
  file: { type: string; size: number },
  use: string,
): { error?: string; warnings: string[] } => {
  const rules = IMAGE_USES[use] || IMAGE_USES.hero;
  if (!TYPES.includes(file.type) || (file.type === 'image/gif' && !rules.gif)) {
    return { error: rules.gif ? 'IMAGE_TYPE' : 'IMAGE_TYPE_NO_GIF', warnings: [] };
  }
  if (file.size > MAX_BYTES) {
    return { error: 'IMAGE_TOO_BIG', warnings: [] };
  }
  return { warnings: file.size > WARN_BYTES ? ['IMAGE_LARGE'] : [] };
};

export interface DimensionWarning { width: number; height: number; wantWidth: number; wantHeight: number }

/** Reads a picture's size in the browser; a shape or width that does not fit the use gives a warning. */
export const dimensionWarning = (file: File, use: string): Promise<DimensionWarning | null> => {
  const { width: wantWidth, height: wantHeight } = IMAGE_USES[use] || IMAGE_USES.hero;
  return new Promise(resolve => {
    const url = URL.createObjectURL(file);
    const image = new Image();
    image.onload = () => {
      URL.revokeObjectURL(url);
      const off = Math.abs(image.width / image.height - wantWidth / wantHeight) > 0.05 || image.width < wantWidth;
      resolve(off ? { width: image.width, height: image.height, wantWidth, wantHeight } : null);
    };
    image.onerror = () => {
      URL.revokeObjectURL(url);
      resolve(null);
    };
    image.src = url;
  });
};
