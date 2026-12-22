"use client";

import { useState, type ImgHTMLAttributes } from "react";

type StoreImageProps = Omit<ImgHTMLAttributes<HTMLImageElement>, "src" | "onError"> & {
  src: string;
  /** Shown instead of a picture that cannot be loaded. */
  fallback?: React.ReactNode;
  onFail?: () => void;
};

/** A pharmacy's own picture, which may be missing on the server: it then leaves no broken image behind. */
export function StoreImage({ src, alt, fallback = null, onFail, ...props }: StoreImageProps) {
  const [failedSrc, setFailedSrc] = useState<string | null>(null);
  const fail = () => {
    setFailedSrc(src);
    onFail?.();
  };

  if (failedSrc === src) return fallback;

  return (
    <img
      {...props}
      src={src}
      alt={alt}
      onError={fail}
      // A server-rendered picture can fail before React listens for the error, so ask it again.
      ref={(image) => {
        if (image?.complete && image.naturalWidth === 0) image.decode?.().catch(fail);
      }}
    />
  );
}
