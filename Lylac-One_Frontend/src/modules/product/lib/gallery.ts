/** The picture to show after moving by delta, wrapping at both ends. */
export function galleryIndex(current: number, delta: number, count: number): number {
  if (count <= 0) return 0;
  return (((current + delta) % count) + count) % count;
}

/** A swipe of at least 40 px: 1 to the next picture (finger moved left), -1 to the previous, else 0. */
export function swipeDirection(startX: number, endX: number, threshold = 40): -1 | 0 | 1 {
  const moved = endX - startX;
  if (Math.abs(moved) < threshold) return 0;
  return moved < 0 ? 1 : -1;
}
