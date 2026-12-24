import { StoreSearchPage } from "@/modules/store/components/StoreSearchPage";
import { parseListQuery, type ListSearchParams } from "@/modules/store/lib/listQuery";

type SearchRouteProps = { searchParams: Promise<ListSearchParams> };

export const metadata = { title: "Search" };

export default async function SearchPage({ searchParams }: SearchRouteProps) {
  const params = await searchParams;
  const q = params.q;
  const query = (Array.isArray(q) ? q[0] : q) || "";
  return <StoreSearchPage query={query.slice(0, 100)} list={parseListQuery(params)} />;
}
