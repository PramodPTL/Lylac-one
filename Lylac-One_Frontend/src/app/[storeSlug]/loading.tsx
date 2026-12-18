import { StoreState } from "@/modules/store/components/StoreState";

export default function StoreLoading() {
  return (
    <div className="container py-10">
      <StoreState kind="loading" title="Loading" />
    </div>
  );
}
