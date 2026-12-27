"use client";

import { useRef, useState, type KeyboardEvent, type PointerEvent } from "react";
import * as Dialog from "@radix-ui/react-dialog";
import { ChevronLeft, ChevronRight, X, ZoomIn } from "lucide-react";
import { SmartImage } from "@/shared/components/SmartImage";
import { galleryIndex, swipeDirection } from "@/modules/product/lib/gallery";
import { useT } from "@/i18n/LanguageProvider";

/**
 * A product's pictures (customer frontend 5.6): the chosen one large, the others as buttons
 * under it. Arrow keys, swipes and the arrow buttons move between pictures, and the large
 * picture opens a full-screen view. No animation is added, so reduced motion needs nothing.
 */
export function ProductGallery({ images, name }: { images: string[]; name: string }) {
  const t = useT();
  const [chosen, setChosen] = useState(0);
  const [zoomed, setZoomed] = useState(false);
  const start = useRef<number | null>(null);
  const count = images.length;
  const index = Math.min(chosen, Math.max(0, count - 1));
  const current = images[index];
  const move = (delta: number) => setChosen((value) => galleryIndex(value, delta, count));
  const alt = (at: number) => (count > 1 ? t("{name}, picture {number} of {count}", { name, number: at + 1, count }) : name);

  const onKeyDown = (event: KeyboardEvent) => {
    if (event.key === "ArrowRight") move(1);
    else if (event.key === "ArrowLeft") move(-1);
    else return;
    event.preventDefault();
  };
  const swipe = {
    onPointerDown: (event: PointerEvent) => {
      start.current = event.clientX;
    },
    onPointerUp: (event: PointerEvent) => {
      if (start.current === null) return;
      const direction = swipeDirection(start.current, event.clientX);
      start.current = null;
      if (direction) move(direction);
    },
    onPointerCancel: () => {
      start.current = null;
    },
  };

  const arrows = count > 1 && (
    <>
      <button
        type="button"
        className="absolute left-2 top-1/2 -translate-y-1/2 rounded-full bg-background/90 p-2 shadow"
        aria-label={t("Previous picture")}
        onClick={() => move(-1)}
      >
        <ChevronLeft className="w-5 h-5" />
      </button>
      <button
        type="button"
        className="absolute right-2 top-1/2 -translate-y-1/2 rounded-full bg-background/90 p-2 shadow"
        aria-label={t("Next picture")}
        onClick={() => move(1)}
      >
        <ChevronRight className="w-5 h-5" />
      </button>
    </>
  );

  return (
    <div>
      {/* Without a picture the box stays short, so the price and buttons are not pushed down. */}
      <div
        role={count > 1 ? "group" : undefined}
        aria-roledescription={count > 1 ? "gallery" : undefined}
        aria-label={count > 1 ? t("Pictures of {name}", { name }) : undefined}
        tabIndex={count > 1 ? 0 : undefined}
        onKeyDown={onKeyDown}
        className={`relative rounded-2xl bg-muted/40 overflow-hidden flex items-center justify-center touch-pan-y ${
          current ? "aspect-square max-h-[520px] w-full" : "aspect-[16/9] md:aspect-[4/3]"
        }`}
        {...swipe}
      >
        {current ? (
          <>
            <SmartImage
              src={current}
              alt={alt(index)}
              className="w-full h-full object-contain"
              sizes="(min-width: 768px) 50vw, 100vw"
              priority
            />
            <button
              type="button"
              className="absolute right-2 bottom-2 rounded-full bg-background/90 p-2 shadow"
              aria-label={t("Enlarge picture")}
              onClick={() => setZoomed(true)}
            >
              <ZoomIn className="w-5 h-5" />
            </button>
            {arrows}
            {count > 1 && (
              <span className="absolute left-2 bottom-2 rounded-full bg-background/90 px-2 py-0.5 text-xs font-semibold" aria-live="polite">
                {index + 1} / {count}
              </span>
            )}
          </>
        ) : (
          <span className="text-sm text-muted-foreground">{t("No picture")}</span>
        )}
      </div>
      {count > 1 && (
        <ul className="mt-3 flex gap-2 overflow-x-auto">
          {images.map((image, at) => (
            <li key={image}>
              <button
                type="button"
                className={`block w-16 h-16 rounded-xl overflow-hidden border-2 ${
                  at === index ? "border-primary" : "border-transparent"
                }`}
                aria-label={t("Picture {number} of {count}", { number: at + 1, count })}
                aria-pressed={at === index}
                onClick={() => setChosen(at)}
              >
                <SmartImage src={image} alt="" className="w-full h-full object-cover" sizes="64px" />
              </button>
            </li>
          ))}
        </ul>
      )}
      <Dialog.Root open={zoomed && Boolean(current)} onOpenChange={setZoomed}>
        <Dialog.Portal>
          <Dialog.Overlay className="fixed inset-0 z-50 bg-black/90" />
          <Dialog.Content
            className="fixed inset-0 z-50 flex items-center justify-center p-4 focus:outline-none"
            onKeyDown={onKeyDown}
            aria-describedby={undefined}
          >
            <Dialog.Title className="sr-only">{alt(index)}</Dialog.Title>
            <div className="relative w-full h-full touch-pan-y" {...swipe}>
              {current && (
                <SmartImage src={current} alt={alt(index)} className="w-full h-full object-contain" sizes="100vw" />
              )}
              {arrows}
              {count > 1 && (
                <span className="absolute left-1/2 bottom-2 -translate-x-1/2 rounded-full bg-background/90 px-2 py-0.5 text-xs font-semibold">
                  {index + 1} / {count}
                </span>
              )}
            </div>
            <Dialog.Close
              className="absolute right-4 top-4 rounded-full bg-background/90 p-2 shadow"
              aria-label={t("Close the enlarged picture")}
            >
              <X className="w-5 h-5" />
            </Dialog.Close>
          </Dialog.Content>
        </Dialog.Portal>
      </Dialog.Root>
    </div>
  );
}
