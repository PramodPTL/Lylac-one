// Colour contrast helpers (plan module 7.4). Store owners pick their own brand colours, so
// the text drawn on them is chosen to stay readable (WCAG 2.1 contrast ratios).

const WHITE = "#FFFFFF";
const DARK = "#111827";

/** Red, green and blue (0 to 255) of a #rgb or #rrggbb colour, or null for anything else. */
export function parseHex(color: string | null | undefined): [number, number, number] | null {
  const match = /^#([0-9a-f]{3}|[0-9a-f]{6})$/i.exec(String(color ?? "").trim());
  if (!match) return null;
  const hex = match[1].length === 3 ? match[1].replace(/./g, (c) => c + c) : match[1];
  return [0, 2, 4].map((i) => parseInt(hex.slice(i, i + 2), 16)) as [number, number, number];
}

function luminance([r, g, b]: [number, number, number]): number {
  const channel = (value: number) => {
    const c = value / 255;
    return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
  };
  return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b);
}

/** The contrast ratio of two colours, from 1 to 21, or null when either is not a hex colour. */
export function contrastRatio(a: string, b: string): number | null {
  const ca = parseHex(a);
  const cb = parseHex(b);
  if (!ca || !cb) return null;
  const [light, dark] = [luminance(ca), luminance(cb)].sort((x, y) => y - x);
  return (light + 0.05) / (dark + 0.05);
}

/**
 * The text colour to draw on a background: white when white reaches the ratio (4.5 for body
 * text, 3 for large text), otherwise whichever of white and near-black reads better.
 * A background that is not a hex colour keeps white text, as before.
 */
export function readableTextOn(background: string | null | undefined, minimumRatio = 4.5): string {
  const onWhite = contrastRatio(String(background ?? ""), WHITE);
  if (onWhite === null || onWhite >= minimumRatio) return WHITE;
  const onDark = contrastRatio(String(background), DARK) ?? 0;
  return onDark > onWhite ? DARK : WHITE;
}
