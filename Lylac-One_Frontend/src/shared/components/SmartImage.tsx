"use client";
import Image from "next/image";
import { canOptimiseImage, imageHosts } from "@/config/imageHosts";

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
  if (src && canOptimiseImage(src, HOSTS)) {
    return (
      <span className="relative block w-full h-full">
        <Image src={src} alt={alt} fill sizes={sizes} priority={priority} className={className} />
      </span>
    );
  }
  return (
    // eslint-disable-next-line @next/next/no-img-element -- hosts outside the optimiser's list
    <img
      src={src ?? undefined}
      alt={alt}
      className={className}
      loading={priority ? "eager" : "lazy"}
      decoding="async"
    />
  );
}
