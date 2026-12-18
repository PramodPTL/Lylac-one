import { notFound, permanentRedirect } from "next/navigation";
import { storePaths } from "@/lib/storeSlug";
import { getStore } from "@/modules/store/services/store.service";

export const dynamic = "force-dynamic";

// Stores used to open at /store/<store code, lower-cased>. They now open at
// /<web address name> (plan module 4.1), which can differ from the code, so old links
// look the store up by its code and move to its new address.
export default async function OldStoreAddress({ params }: { params: Promise<{ slug: string }> }) {
  const { slug } = await params;
  let code = "";
  try {
    code = decodeURIComponent(slug || "").trim().toUpperCase();
  } catch {
    notFound();
  }
  if (!code) notFound();
  const store = await getStore(code);
  if (!store) notFound();
  permanentRedirect(storePaths.home(store.slug));
}
