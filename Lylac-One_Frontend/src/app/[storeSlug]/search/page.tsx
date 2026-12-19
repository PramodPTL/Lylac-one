import { StoreSearchPage } from "@/modules/store/components/StoreSearchPage";
import { brandFromParam, pageFromParam } from "@/modules/store/components/storePaging";

type SearchRouteProps = { searchParams: Promise<{ q?: string | string[]; page?: string | string[]; brand?: string | string[] }> };

export const metadata = { title: "Search" };

export default async function SearchPage({ searchParams }: SearchRouteProps) {
  const { q, page, brand } = await searchParams;
  const query = (Array.isArray(q) ? q[0] : q) || "";
  return <StoreSearchPage query={query.slice(0, 100)} page={pageFromParam(page)} brand={brandFromParam(brand)} />;
}
