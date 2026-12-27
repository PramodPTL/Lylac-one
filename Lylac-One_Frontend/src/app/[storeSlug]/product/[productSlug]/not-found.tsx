"use client";

import Link from "next/link";
import { storePaths } from "@/lib/storeSlug";
import { useStoreShell } from "@/modules/store/components/StoreShell";
import { StoreState } from "@/modules/store/components/StoreState";
import { useT } from "@/i18n/LanguageProvider";

// Inside the store's layout, so the pharmacy's header and colours stay.
export default function ProductNotFound() {
  const t = useT();
  const { store, theme } = useStoreShell();
  return (
    <main className="container py-10">
      <StoreState kind="empty" theme={theme} title={t("{name} does not list this product.", { name: store.name })} />
      <p className="text-center mt-4">
        <Link href={storePaths.home(store.slug)} className="font-semibold" style={{ color: theme.primary }}>
          {t("Back to {name}", { name: store.name })}
        </Link>
      </p>
    </main>
  );
}
