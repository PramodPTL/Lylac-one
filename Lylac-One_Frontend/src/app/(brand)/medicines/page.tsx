import type { Metadata } from "next";
import Link from "next/link";
import { getT } from "@/i18n/server";
import { ArticlePager } from "@/modules/articles/components/ArticlePager";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";
import { ListedMedicineCard } from "@/modules/directory/components/ListedMedicineCard";
import { medicinesHref, parseMedicinesQuery, SEARCH_MAX, type AddressParams } from "@/modules/directory/lib/medicinesQuery";
import { listMedicines } from "@/modules/directory/services/directory.service";

// Products across the pharmacies that agreed to be listed (brand site plan, module 6.3). Lylac-One
// promotes no prescription medicine, so the API leaves those out, and the page says so.
type Props = { searchParams: Promise<AddressParams> };

export async function generateMetadata({ searchParams }: Props): Promise<Metadata> {
  const t = await getT();
  const { q, page } = parseMedicinesQuery(await searchParams);
  const metadata = await brandMetadata({
    title: page > 1 ? `${t("Medicines")} (${t("Page {page}", { page })})` : t("Medicines"),
    description: t("Health products from local pharmacies on Lylac-One, each with its price, its stock and the pharmacy that sells it."),
    path: medicinesHref({ q: "", sort: "name", page }),
  });
  // search results are for people, not for search engines
  return q ? { ...metadata, robots: { index: false, follow: true } } : metadata;
}

export default async function MedicinesPage({ searchParams }: Props) {
  const query = parseMedicinesQuery(await searchParams);
  const t = await getT();
  const list = await listMedicines({ ...query, page: query.page - 1 }).catch(() => null);
  const field = "h-11 rounded-full border border-input bg-background px-4 text-base";
  const link = "font-semibold underline underline-offset-4";
  const ownPharmacy = <Link href="/?view=all-pharmacies" className={link}>{t("Find your pharmacy")}</Link>;
  return (
    <div className="container py-10 md:py-14">
      <h1 className="text-3xl font-extrabold tracking-tight md:text-4xl">{t("Medicines")}</h1>
      <p className="mt-3 max-w-2xl text-muted-foreground">
        {t("Only products sold without a prescription are listed here. For prescription medicines, open your pharmacy's own store.")}{" "}
        {ownPharmacy}
      </p>

      <form action="/medicines" role="search" className="mt-6 flex flex-wrap gap-2">
        <input
          type="search"
          name="q"
          defaultValue={query.q}
          key={query.q}
          maxLength={SEARCH_MAX}
          aria-label={t("Search medicines")}
          placeholder={t("Search medicines")}
          className={`${field} min-w-0 flex-1 basis-60`}
        />
        <select name="sort" defaultValue={query.sort} key={`sort-${query.sort}`} aria-label={t("Sort by")} className={field}>
          <option value="name">{t("Name")}</option>
          <option value="newest">{t("Newest")}</option>
        </select>
        <button type="submit" className="h-11 rounded-full bg-primary px-6 font-semibold text-primary-foreground">{t("Search")}</button>
      </form>

      {!list ? (
        <p role="alert" className="mt-8">
          {t("The medicines could not be loaded.")} <Link href={medicinesHref(query)} className={link}>{t("Try again")}</Link>
        </p>
      ) : list.items.length > 0 ? (
        <>
          <p className="mt-6 text-sm text-muted-foreground" role="status">
            {t(list.total === 1 ? "{total} product" : "{total} products", { total: list.total })}
          </p>
          <ul className="mt-3 grid grid-cols-2 gap-3 sm:grid-cols-3 md:gap-4 lg:grid-cols-5">
            {list.items.map((item) => <ListedMedicineCard key={`${item.store.code}-${item.product.id}`} item={item} t={t} />)}
          </ul>
        </>
      ) : (
        <div className="mt-8 rounded-xl border p-6 text-center">
          <p className="font-semibold">
            {query.q ? t("No product matches \"{q}\".", { q: query.q }) : query.page > 1 ? t("There is no page {page}.", { page: query.page }) : t("No pharmacy lists its products here yet.")}
          </p>
          <p className="mt-3 flex flex-wrap justify-center gap-x-6 gap-y-2">
            {(query.q || query.page > 1) && <Link href="/medicines" className={link}>{t("Show all")}</Link>}
            <Link href="/?view=search" className={link}>{t("Search one pharmacy")}</Link>
            {ownPharmacy}
          </p>
        </div>
      )}
      <ArticlePager
        t={t}
        page={query.page}
        totalPages={list?.totalPages ?? 0}
        hrefFor={(page) => medicinesHref({ ...query, page })}
        labels={{ pages: t("Pages"), previous: t("Previous"), next: t("Next") }}
      />
    </div>
  );
}
