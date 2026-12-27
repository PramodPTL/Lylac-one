"use client";
import { useState } from "react";
import Image from "next/image";
import { ImageOff } from "lucide-react";
import { canOptimiseImage, imageHosts } from "@/config/imageHosts";
import { useT } from "@/i18n/LanguageProvider";

// NEXT_PUBLIC_* values are inlined at build time, so they are read one by one.
const HOSTS = imageHosts({
  NEXT_PUBLIC_API_URL: process.env.NEXT_PUBLIC_API_URL,
  NEXT_PUBLIC_IMAGE_HOSTS: process.env.NEXT_PUBLIC_IMAGE_HOSTS,
});

type SmartImageProps = {
  src: string | null | undefined;
  alt: string;
  className?: string;
  /** How wide the picture shows, for choosing a size, e.g. "(min-width: 768px) 25vw, 50vw". */
  sizes: string;
  priority?: boolean;
};

/**
 * A picture that fills its box (plan module 7.5). Pictures from the API host or another
 * listed host go through Next.js image optimisation, sized for the screen; any other picture
 * is shown as it is, loaded only when it scrolls into view.
 */
export function SmartImage({ src, alt, className, sizes, priority = false }: SmartImageProps) {
  const t = useT();
  const [failedSrc, setFailedSrc] = useState<string | null>(null);
  // No picture, or one that does not load: a quiet placeholder, not a broken image.
  if (!src || failedSrc === src) {
    return (
      <span
        className="flex w-full h-full items-center justify-center bg-muted text-muted-foreground/50"
        {...(alt ? { role: "img", "aria-label": t("{alt} (no picture)", { alt }) } : { "aria-hidden": true })}
      >
        <ImageOff className="w-1/4 h-1/4 max-w-10 max-h-10" aria-hidden />
      </span>
    );
  }
  if (canOptimiseImage(src, HOSTS)) {
    return (
      <span className="relative block w-full h-full">
        <Image
          src={src}
          alt={alt}
          fill
          sizes={sizes}
          priority={priority}
          className={className}
          onError={() => setFailedSrc(src)}
        />
      </span>
    );
  }
  return (
    // eslint-disable-next-line @next/next/no-img-element -- hosts outside the optimiser's list
    <img
      src={src}
      onError={() => setFailedSrc(src)}
      alt={alt}
      className={className}
      loading={priority ? "eager" : "lazy"}
      decoding="async"
    />
  );
}
