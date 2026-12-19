"use client";

import { useRouter } from "next/navigation";
import { useManufacturers } from "@/shared/hooks/useCatalog";
import { useStoreShell } from "./StoreShell";

function BrandSelect({
  brands,
  value,
  hrefFor,
}: {
  brands: { id: number; name: string }[];
  value: string;
  hrefFor: (brand: string) => string;
}) {
  const router = useRouter();
  return (
    <label className="inline-flex items-center gap-2 text-sm mb-6">
      <span className="font-semibold">Brand</span>
      <select
        className="h-10 rounded-full border bg-background px-3"
        value={value}
        onChange={(event) => router.push(hrefFor(event.target.value))}
      >
        <option value="">All brands</option>
        {brands.map((brand) => (
          <option key={brand.id} value={brand.id}>
            {brand.name}
          </option>
        ))}
      </select>
    </label>
  );
}

/** Narrows a list to one of this store's brands; nothing shows when the store has none. */
export function BrandFilter({ value, hrefFor }: { value: string; hrefFor: (brand: string) => string }) {
  const { store } = useStoreShell();
  const manufacturers = useManufacturers(store.code);
  const brands = (manufacturers.data || []).flatMap((entry) =>
    entry.id == null ? [] : [{ id: entry.id, name: entry.name || entry.code || String(entry.id) }],
  );
  if (!brands.length) return null;
  return (
    <div>
      <BrandSelect brands={brands} value={value} hrefFor={hrefFor} />
    </div>
  );
}

/** A list's address with its brand and page. */
export function listHref(base: string, brand: string, page = 1): string {
  const [path, query] = base.split("?");
  const params = new URLSearchParams(query);
  if (brand) params.set("brand", brand);
  if (page > 1) params.set("page", String(page));
  const text = params.toString();
  return text ? `${path}?${text}` : path;
}
