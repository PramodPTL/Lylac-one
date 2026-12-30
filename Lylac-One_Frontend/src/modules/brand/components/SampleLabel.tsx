"use client";

import { useT } from "@/i18n/LanguageProvider";

/** Marks a value that is still a placeholder (content/company.ts). */
export function SampleLabel() {
  const t = useT();
  return (
    <span className="ml-1.5 inline-block rounded-sm border border-border px-1 align-middle text-[11px] font-medium leading-4 text-muted-foreground">
      {t("Sample")}
    </span>
  );
}
