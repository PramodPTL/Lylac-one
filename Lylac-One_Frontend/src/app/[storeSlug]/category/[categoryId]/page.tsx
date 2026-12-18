import { notFound } from "next/navigation";
import { StoreCategoryPage } from "@/modules/store/components/StoreCategoryPage";
import { pageFromParam } from "@/modules/store/components/storePaging";

type CategoryRouteProps = {
  params: Promise<{ storeSlug: string; categoryId: string }>;
  searchParams: Promise<{ page?: string | string[] }>;
};

export const metadata = { title: "Category" };

export default async function CategoryPage({ params, searchParams }: CategoryRouteProps) {
  const { categoryId } = await params;
  const { page } = await searchParams;
  if (!/^\d+$/.test(categoryId)) notFound();
  return <StoreCategoryPage categoryId={categoryId} page={pageFromParam(page)} />;
}
