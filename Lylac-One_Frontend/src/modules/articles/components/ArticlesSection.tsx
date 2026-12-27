"use client";

import Link from "next/link";
import { storePaths } from "@/lib/storeSlug";
import type { HomeContext } from "@/modules/store/sections/context";
import type { PlacedSection } from "@/modules/store/sections/layout";
import { useChosenArticles } from "../hooks/useArticles";
import { ArticleCard } from "./ArticleCard";
import { useT } from "@/i18n/LanguageProvider";

function chosenIds(value: unknown): number[] {
  if (!Array.isArray(value)) return [];
  return value.map(Number).filter((id) => Number.isInteger(id) && id > 0).slice(0, 12);
}

/** The ARTICLES home section (storefront plan R5): chosen published articles; nothing while off or none is live. */
export function ArticlesSection({ ctx, section }: { ctx: HomeContext; section: PlacedSection }) {
  const t = useT();
  const limit = Math.min(12, Math.max(1, Number(section.settings.limit) || 3));
  const { articles } = useChosenArticles(chosenIds(section.settings.articleIds), limit);
  if (!articles.length) return null;
  const id = `articles-${section.key}`;
  return (
    <section id="articles" className="container mt-10" aria-labelledby={id}>
      <div className="flex items-end justify-between gap-4 mb-4">
        <h2 id={id} className="text-xl md:text-2xl font-extrabold tracking-tight">{section.record?.title || t("Health articles")}</h2>
        <Link href={storePaths.articles(ctx.store.slug)} className="text-sm font-semibold hover:underline" style={{ color: ctx.theme.primary }}>
          {t("All articles")}
        </Link>
      </div>
      <ul className="grid gap-3 md:grid-cols-3">
        {articles.map((article) => (
          <ArticleCard key={article.id} article={article} t={t} href={storePaths.article(ctx.store.slug, article.slug)} />
        ))}
      </ul>
    </section>
  );
}
