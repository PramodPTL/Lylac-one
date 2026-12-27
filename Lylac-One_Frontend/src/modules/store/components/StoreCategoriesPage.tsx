"use client";

import Link from "next/link";
import { storePaths } from "@/lib/storeSlug";
import { useCategories } from "@/shared/hooks/useCatalog";
import { categoryTree, type CategoryNode } from "../lib/categoryTree";
import { assetUrl } from "../lib/typedLink";
import { useStoreShell } from "./StoreShell";
import { StoreImage } from "./StoreImage";
import { StoreState } from "./StoreState";
import { useT } from "@/i18n/LanguageProvider";

/** Every visible category of the store, as a tree with product counts (storefront plan §8.4). */
export function StoreCategoriesPage() {
  const t = useT();
  const { store, theme } = useStoreShell();
  const categories = useCategories(store.code);
  const tree = categoryTree(categories.data || []);

  return (
    <main className="container py-8">
      <nav aria-label={t("Breadcrumb")} className="text-sm text-muted-foreground mb-4">
        <Link href={storePaths.home(store.slug)} className="hover:underline">
          {store.name}
        </Link>{" "}
        / <span className="text-foreground">{t("All categories")}</span>
      </nav>
      <h1 className="text-2xl md:text-3xl font-extrabold mb-6">{t("All categories")}</h1>
      {categories.isError ? (
        <StoreState kind="error" theme={theme} title={t("We could not load the categories.")} onRetry={() => categories.refetch()} />
      ) : categories.isLoading ? (
        <StoreState kind="loading" theme={theme} title={t("Loading categories")} />
      ) : !tree.length ? (
        <StoreState
          kind="empty"
          theme={theme}
          title={t("This store has no categories yet.")}
          action={{ label: t("Back to {name}", { name: store.name }), onClick: () => window.location.assign(storePaths.home(store.slug)) }}
        />
      ) : (
        <ul className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
          {tree.map((category) => (
            <CategoryCard key={category.id} category={category} storeSlug={store.slug} accent={theme.primary} />
          ))}
        </ul>
      )}
    </main>
  );
}

function CategoryCard({ category, storeSlug, accent }: { category: CategoryNode; storeSlug: string; accent: string }) {
  const t = useT();
  const picture = assetUrl(category.image);
  const letter = (category.name || "?").charAt(0).toUpperCase();
  const tile = (
    <span
      className="flex h-14 w-14 shrink-0 items-center justify-center rounded-xl text-xl font-extrabold text-white"
      style={{ background: accent }}
      aria-hidden
    >
      {letter}
    </span>
  );
  return (
    <li className="rounded-2xl border border-border p-4">
      <Link href={storePaths.category(storeSlug, category.id)} className="flex items-center gap-3 min-h-11">
        {picture ? (
          <StoreImage src={picture} alt="" className="h-14 w-14 shrink-0 rounded-xl object-cover" fallback={tile} />
        ) : (
          tile
        )}
        <span className="min-w-0">
          <span className="block font-bold line-clamp-2">{category.name}</span>
          {category.productCount !== null && (
            <span className="block text-sm text-muted-foreground">
              {t(category.productCount === 1 ? "{total} product" : "{total} products", { total: category.productCount })}
            </span>
          )}
        </span>
      </Link>
      {category.children.length > 0 && (
        <ul className="mt-3 flex flex-wrap gap-2" aria-label={t("Inside {name}", { name: category.name })}>
          {category.children.map((child) => (
            <li key={child.id}>
              <Link
                href={storePaths.category(storeSlug, child.id)}
                className="inline-flex min-h-11 items-center rounded-full border border-border px-3 text-sm font-semibold"
              >
                {child.name}
                {child.productCount !== null && <span className="ml-1 text-muted-foreground">({child.productCount})</span>}
              </Link>
            </li>
          ))}
        </ul>
      )}
    </li>
  );
}
