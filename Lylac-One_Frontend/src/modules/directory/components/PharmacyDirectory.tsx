import Link from "next/link";
import { ArticlePager } from "@/modules/articles/components/ArticlePager";
import { getBrandT } from "@/modules/brand/i18n/server";
import { BRAND_PAGES } from "@/modules/brand/lib/brandPaths";
import { SEARCH_MAX } from "../lib/medicinesQuery";
import { pharmaciesHref, type PharmaciesQuery } from "../lib/pharmaciesQuery";
import { listPharmacies, type ListedCity } from "../services/directory.service";
import { PharmacyCards } from "./PharmacyCards";

/**
 * The pharmacies that agreed to be listed (brand site plan, module 8.1), in one city or in all.
 * `cities` is null when they could not be loaded.
 */
export async function PharmacyDirectory({ city, cities, query }: { city: ListedCity | null; cities: ListedCity[] | null; query: PharmaciesQuery }) {
  const b = await getBrandT();
  const name = city?.name ?? null;
  const list = cities && (await listPharmacies({ city: name ?? undefined, q: query.q, page: query.page - 1 }).catch(() => null));
  const link = "font-semibold underline underline-offset-4";
  return (
    <div className="container py-10 md:py-14">
      {name && (
        <nav aria-label={b("Where you are")} className="text-sm">
          <Link href={pharmaciesHref(null)} className="inline-block py-1 underline underline-offset-4">{b("All cities")}</Link>
        </nav>
      )}
      <h1 className="text-3xl font-extrabold tracking-tight text-balance md:text-4xl">
        {name ? b("Pharmacies in {city}", { city: name }) : b("Pharmacies on Lylac-One")}
      </h1>
      <p className="mt-3 max-w-2xl text-muted-foreground">
        {b("These pharmacies chose to be listed here. Other pharmacies also sell through Lylac-One.")}{" "}
        <Link href="/?view=all-pharmacies" className={link}>{b("Pharmacies near me")}</Link>
      </p>

      {!name && cities && cities.length > 0 && (
        <nav aria-label={b("Cities")} className="mt-6">
          <ul className="flex flex-wrap gap-2">
            {cities.map((entry) => (
              <li key={entry.name}>
                <Link href={pharmaciesHref(entry.name)} className="inline-flex min-h-11 items-center gap-2 rounded-full border px-4 text-sm font-semibold hover:bg-muted">
                  {entry.name} <span className="font-normal text-muted-foreground">{entry.pharmacies}</span>
                </Link>
              </li>
            ))}
          </ul>
        </nav>
      )}

      {(query.q || (list && list.total > 0)) && (
        <form action={pharmaciesHref(name)} role="search" className="mt-6 flex max-w-xl flex-wrap gap-2">
          <input
            type="search"
            name="q"
            defaultValue={query.q}
            key={query.q}
            maxLength={SEARCH_MAX}
            aria-label={b("Pharmacy name")}
            placeholder={b("Pharmacy name")}
            className="h-11 min-w-0 flex-1 basis-60 rounded-full border border-input bg-background px-4 text-base"
          />
          <button type="submit" className="h-11 rounded-full bg-primary px-6 font-semibold text-primary-foreground">{b("Search")}</button>
        </form>
      )}

      {!list ? (
        <p role="alert" className="mt-8">
          {b("The pharmacies could not be loaded.")} <Link href={pharmaciesHref(name, query)} className={link}>{b("Try again")}</Link>
        </p>
      ) : list.items.length > 0 ? (
        <>
          <p className="mt-6 text-sm text-muted-foreground" role="status">
            {b(list.total === 1 ? "{total} pharmacy" : "{total} pharmacies", { total: list.total })}
          </p>
          <PharmacyCards stores={list.items} />
        </>
      ) : (
        <div className="mt-8 rounded-xl border p-6 text-center">
          <p className="font-semibold">
            {query.q
              ? b("No pharmacy here is called \"{q}\".", { q: query.q })
              : query.page > 1
                ? b("There is no page {page}.", { page: query.page })
                : b("No pharmacy is listed here yet.")}
          </p>
          <p className="mt-3 flex flex-wrap justify-center gap-x-6 gap-y-2">
            {(query.q || query.page > 1) && <Link href={pharmaciesHref(name)} className={link}>{b("Show all")}</Link>}
            <Link href={BRAND_PAGES.forPharmacies.path} className={link}>{b("Put your pharmacy online")}</Link>
          </p>
        </div>
      )}
      <ArticlePager
        t={b}
        page={query.page}
        totalPages={list?.totalPages ?? 0}
        hrefFor={(page) => pharmaciesHref(name, { ...query, page })}
        labels={{ pages: b("Pages"), previous: b("Previous"), next: b("Next") }}
      />
    </div>
  );
}
