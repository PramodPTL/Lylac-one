"use client";

import { StoreState } from "@/modules/store/components/StoreState";
import { useT } from "@/i18n/LanguageProvider";

export default function StoreLoading() {
  const t = useT();
  return (
    <div className="container py-10">
      <StoreState kind="loading" title={t("Loading")} />
    </div>
  );
}
