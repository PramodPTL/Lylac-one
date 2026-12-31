import { Heart } from "lucide-react";

/** The Lylac-One mark and name. */
export function BrandLogo({ small = false }: { small?: boolean }) {
  return (
    <span className="flex items-center gap-2">
      <span
        className={`flex items-center justify-center bg-linear-to-br from-primary to-secondary ${
          small ? "h-8 w-8 rounded-lg" : "h-9 w-9 rounded-xl shadow-soft"
        }`}
      >
        <Heart className={`${small ? "h-4 w-4" : "h-5 w-5"} text-white`} fill="white" aria-hidden />
      </span>
      <span className={`${small ? "text-lg" : "text-xl"} font-bold tracking-tight text-primary`}>
        Lylac-<span className="text-secondary dark:text-primary">One</span>
      </span>
    </span>
  );
}
