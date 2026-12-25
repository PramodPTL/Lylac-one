"use client";

import { useEffect, useRef, type ReactNode } from "react";
import { analyticsEnabled, track } from "../lib/events";

/**
 * Counts a home page section once per page view when at least half of it comes into view. It adds
 * a wrapper only while analytics are on, so the page is unchanged otherwise.
 */
export function SeenTracker({ store, target, on, children }: { store: string; target: string; on: boolean; children: ReactNode }) {
  const ref = useRef<HTMLDivElement>(null);
  useEffect(() => {
    const node = ref.current;
    if (!on || !node || typeof IntersectionObserver === "undefined") return;
    const observer = new IntersectionObserver((entries) => {
      const entry = entries[0];
      if (entry?.isIntersecting && entry.boundingClientRect.height > 0 && analyticsEnabled()) {
        track(store, "SECTION_SEEN", target);
        observer.disconnect();
      }
    }, { threshold: 0.5 });
    observer.observe(node);
    return () => observer.disconnect();
  }, [on, store, target]);
  if (!on) return <>{children}</>;
  return <div ref={ref} data-section-target={target}>{children}</div>;
}

/** What a section is counted as: its saved id when it has one, otherwise its place in today's page. */
export function sectionTarget(section: { key: string; record?: { id?: number | string | null } | null }): string {
  const id = section.record?.id;
  if (typeof id === "number" || (typeof id === "string" && /^\d{1,18}$/.test(id))) return String(id);
  return section.key.replace(/[^A-Za-z0-9_:-]/g, "").slice(0, 60) || "section";
}
