import { StoreSearchPage } from "@/modules/store/components/StoreSearchPage";
import { parseListQuery, type ListSearchParams } from "@/modules/store/lib/listQuery";
import { getT } from "@/i18n/server";

type SearchRouteProps = { searchParams: Promise<ListSearchParams> };

export async function generateMetadata() {
  const t = await getT();
  return { title: t("Search"), robots: { index: false } };
}

export default async function SearchPage({ searchParams }: SearchRouteProps) {
  const params = await searchParams;
  const q = params.q;
  const query = (Array.isArray(q) ? q[0] : q) || "";
  return <StoreSearchPage query={query.slice(0, 100)} list={parseListQuery(params)} />;
}
