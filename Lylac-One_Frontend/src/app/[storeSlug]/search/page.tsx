import { StoreSearchPage } from "@/modules/store/components/StoreSearchPage";
import { pageFromParam } from "@/modules/store/components/storePaging";

type SearchRouteProps = { searchParams: Promise<{ q?: string | string[]; page?: string | string[] }> };

export const metadata = { title: "Search" };

export default async function SearchPage({ searchParams }: SearchRouteProps) {
  const { q, page } = await searchParams;
  const query = (Array.isArray(q) ? q[0] : q) || "";
  return <StoreSearchPage query={query.slice(0, 100)} page={pageFromParam(page)} />;
}
