"use client";
import { ArrowLeft, Pill } from "lucide-react";
import { StoreState } from "@/modules/store/components/StoreState";
import { useCategories } from "@/hooks/useCatalog";
import { STORE_CODE } from "@/lib/api";
import { useOpenCategory } from "@/modules/marketplace/hooks/useOpenCategory";
import { useT } from "@/i18n/LanguageProvider";

// All categories, from the configured store's catalogue (plan module 7.1 replaced the
// built-in sample list). A category opens that store's category page.
export function CategoriesView({ onBack, onNavigate }: { onBack: () => void; onNavigate: (view: string) => void }) {
  const t = useT();
  const categories = useCategories(STORE_CODE);
  const openCategory = useOpenCategory(() => onNavigate("search"));
  const list = categories.data ?? [];

  return (
    <div className="pb-24 md:pb-8">
      <div className="sticky top-0 z-30 bg-background/95 backdrop-blur-sm border-b border-border">
        <div className="container flex items-center gap-2 py-3">
          <button aria-label={t("Back")} onClick={onBack} className="p-2 -ml-2 rounded-full hover:bg-muted md:hidden">
            <ArrowLeft className="w-5 h-5" />
          </button>
          <h1 className="text-lg font-bold">{t("All Categories")}</h1>
        </div>
      </div>
      <div className="container py-4">
        {categories.isLoading ? (
          <StoreState kind="loading" title={t("Loading categories")} />
        ) : categories.isError ? (
          <StoreState kind="error" title={t("Categories could not be loaded")} onRetry={() => categories.refetch()} />
        ) : list.length === 0 ? (
          <StoreState kind="empty" title={t("No categories yet")} />
        ) : (
          <div className="grid grid-cols-3 sm:grid-cols-4 md:grid-cols-6 gap-4">
            {list.map((c) => (
              <button
                key={c.id ?? c.code ?? c.name}
                onClick={() => openCategory(c.id)}
                className="flex flex-col items-center gap-2 p-3 rounded-2xl border border-border hover:shadow-card transition bg-card"
              >
                <div className="w-14 h-14 rounded-xl bg-accent text-primary flex items-center justify-center">
                  <Pill className="w-6 h-6" />
                </div>
                <span className="text-xs font-semibold text-center">{c.name}</span>
              </button>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
