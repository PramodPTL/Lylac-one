import { notFound, redirect } from "next/navigation";
import { STORE_CODE } from "@/lib/api";
import { storePaths } from "@/lib/storeSlug";
import { getCategory } from "@/modules/medicine/services/medicine.service";
import { getStore } from "@/modules/store/services/store.service";

// Categories belong to a pharmacy (the marketplace shows those of the configured store), so a
// category's address leads to that store's category page (brand site plan, module 6.4).
export default async function CategoryPage({ params }: { params: Promise<{ category: string }> }) {
  const { category } = await params;
  const id = /^\d{1,18}$/.test(category) ? Number(category) : null;
  if (id === null) notFound();
  const [found, store] = await Promise.all([getCategory(id, STORE_CODE).catch(() => null), getStore(STORE_CODE).catch(() => null)]);
  if (!found || !store) notFound();
  redirect(storePaths.category(store.slug, id));
}
