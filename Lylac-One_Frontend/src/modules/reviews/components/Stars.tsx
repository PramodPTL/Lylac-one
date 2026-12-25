import { Star } from "lucide-react";

/** A rating shown as five stars, read out as "4 out of 5 stars". */
export function Stars({ rating, size = "w-4 h-4" }: { rating: number; size?: string }) {
  const value = Math.max(0, Math.min(5, Math.round(rating)));
  return (
    <span className="inline-flex text-amber-600 dark:text-amber-400" role="img" aria-label={`${value} out of 5 stars`}>
      {Array.from({ length: 5 }, (_, i) => (
        <Star key={i} className={`${size} ${i < value ? "fill-current" : ""}`} aria-hidden />
      ))}
    </span>
  );
}
