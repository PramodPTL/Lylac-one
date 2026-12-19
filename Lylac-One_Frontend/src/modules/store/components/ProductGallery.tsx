"use client";

import { useState } from "react";
import { SmartImage } from "@/shared/components/SmartImage";

/** A product's pictures: the chosen one large, the others as buttons under it. */
export function ProductGallery({ images, name }: { images: string[]; name: string }) {
  const [chosen, setChosen] = useState(0);
  const current = images[chosen] ?? images[0];
  return (
    <div>
      {/* Without a picture the box stays short, so the price and buttons are not pushed down. */}
      <div
        className={`rounded-2xl bg-muted/40 overflow-hidden flex items-center justify-center ${
          current ? "aspect-square max-h-[520px] w-full" : "aspect-[16/9] md:aspect-[4/3]"
        }`}
      >
        {current ? (
          <SmartImage
            src={current}
            alt={name}
            className="w-full h-full object-contain"
            sizes="(min-width: 768px) 50vw, 100vw"
            priority
          />
        ) : (
          <span className="text-sm text-muted-foreground">No picture</span>
        )}
      </div>
      {images.length > 1 && (
        <ul className="mt-3 flex gap-2 overflow-x-auto">
          {images.map((image, index) => (
            <li key={image}>
              <button
                type="button"
                className={`block w-16 h-16 rounded-xl overflow-hidden border-2 ${
                  image === current ? "border-primary" : "border-transparent"
                }`}
                aria-label={`Picture ${index + 1} of ${images.length}`}
                aria-pressed={image === current}
                onClick={() => setChosen(index)}
              >
                <SmartImage src={image} alt="" className="w-full h-full object-cover" sizes="64px" />
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
