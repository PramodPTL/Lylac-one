import { StoreComparePage } from "@/modules/store/components/StoreComparePage";
import { getT } from "@/i18n/server";

export async function generateMetadata() {
  const t = await getT();
  return { title: t("Compare products"), robots: { index: false } };
}

export default function ComparePage() {
  return <StoreComparePage />;
}
