import { notFound } from "next/navigation";
import { StoreCategoryPage } from "@/modules/store/components/StoreCategoryPage";
import { parseListQuery, type ListSearchParams } from "@/modules/store/lib/listQuery";

type CategoryRouteProps = {
  params: Promise<{ storeSlug: string; categoryId: string }>;
  searchParams: Promise<ListSearchParams>;
};

export const metadata = { title: "Category" };

export default async function CategoryPage({ params, searchParams }: CategoryRouteProps) {
  const { categoryId } = await params;
  if (!/^\d+$/.test(categoryId)) notFound();
  return <StoreCategoryPage categoryId={categoryId} query={parseListQuery(await searchParams)} />;
}
