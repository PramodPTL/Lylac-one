"use client";

import { useCallback, useEffect, useRef, useState, type KeyboardEvent, type ReactNode } from "react";
import { ChevronLeft, ChevronRight, Pause, Play } from "lucide-react";
import { scrollBehavior } from "@/lib/motion";
import { useT } from "@/i18n/LanguageProvider";

export interface CarouselSlide {
  key: string;
  /** Plain-text name for the slide's group label ("Slide 2 of 5: <name>"). */
  name: string;
  content: ReactNode;
}

const INTERVAL_MS = 6000;

function prefersReducedMotion(): boolean {
  return typeof window !== "undefined" && typeof window.matchMedia === "function"
    && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
}

/**
 * A banner carousel on browser scroll-snap (storefront plan §8.4), no library. It plays every 6
 * seconds and pauses on hover, focus, touch, a hidden tab and the pause button; it does not play
 * with reduced motion. Previous, next, named dots, swipe and the arrow keys move it, and only a
 * move the customer makes is announced. One slide shows no controls.
 */
export function ImageCarousel({
  label,
  slides,
  autoplay = true,
  accent = "currentColor",
}: {
  label: string;
  slides: CarouselSlide[];
  autoplay?: boolean;
  accent?: string;
}) {
  const t = useT();
  const track = useRef<HTMLDivElement>(null);
  const [index, setIndex] = useState(0);
  const [paused, setPaused] = useState(false);
  const [hovered, setHovered] = useState(false);
  const [focused, setFocused] = useState(false);
  const [hidden, setHidden] = useState(false);
  const [reduced, setReduced] = useState(false);
  const [announce, setAnnounce] = useState("");
  const count = slides.length;

  useEffect(() => {
    // read in an effect, so the server and the first browser render agree
    const query = typeof window.matchMedia === "function" ? window.matchMedia("(prefers-reduced-motion: reduce)") : null;
    const update = () => setReduced(prefersReducedMotion());
    update();
    query?.addEventListener?.("change", update);
    const visibility = () => setHidden(document.visibilityState === "hidden");
    document.addEventListener("visibilitychange", visibility);
    return () => {
      query?.removeEventListener?.("change", update);
      document.removeEventListener("visibilitychange", visibility);
    };
  }, []);

  const goTo = useCallback(
    (next: number, byCustomer: boolean) => {
      if (!count) return;
      const target = ((next % count) + count) % count;
      const element = track.current;
      if (element && typeof element.scrollTo === "function") {
        element.scrollTo({ left: target * element.clientWidth, behavior: scrollBehavior() });
      }
      setIndex(target);
      if (byCustomer) setAnnounce(t("Slide {number} of {count}: {name}", { number: target + 1, count, name: slides[target]?.name ?? "" }));
    },
    [count, slides, t],
  );

  const playing = autoplay && count > 1 && !paused && !hovered && !focused && !hidden && !reduced;
  useEffect(() => {
    if (!playing) return;
    const timer = window.setInterval(() => goTo(index + 1, false), INTERVAL_MS);
    return () => window.clearInterval(timer);
  }, [playing, index, goTo]);

  // a swipe or scroll moves the dots
  const onScroll = () => {
    const element = track.current;
    if (!element || !element.clientWidth) return;
    const current = Math.round(element.scrollLeft / element.clientWidth);
    if (current !== index) setIndex(Math.max(0, Math.min(count - 1, current)));
  };

  const onKeyDown = (event: KeyboardEvent<HTMLElement>) => {
    if (event.key === "ArrowRight") {
      event.preventDefault();
      goTo(index + 1, true);
    } else if (event.key === "ArrowLeft") {
      event.preventDefault();
      goTo(index - 1, true);
    }
  };

  if (!count) return null;
  const single = count === 1;
  return (
    <section
      aria-roledescription="carousel"
      aria-label={label}
      className="relative"
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
      onFocusCapture={() => setFocused(true)}
      onBlurCapture={(event) => {
        if (!event.currentTarget.contains(event.relatedTarget as Node | null)) setFocused(false);
      }}
      onTouchStart={() => setPaused(true)}
      onKeyDown={single ? undefined : onKeyDown}
    >
      {/* The track takes the keyboard focus, so its slides can be moved without a mouse (axe
          scrollable-region-focusable); the arrow keys work from here through the section. */}
      <div
        ref={track}
        onScroll={onScroll}
        tabIndex={0}
        className="flex overflow-x-auto snap-x snap-mandatory no-scrollbar focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2"
        style={{ scrollBehavior: "auto" }}
      >
        {slides.map((slide, position) => (
          <div
            key={slide.key}
            role="group"
            aria-roledescription="slide"
            aria-label={t("Slide {number} of {count}: {name}", { number: position + 1, count, name: slide.name })}
            aria-hidden={position !== index ? true : undefined}
            className="w-full shrink-0 snap-start"
          >
            {slide.content}
          </div>
        ))}
      </div>
      {!single && (
        <div className="mt-3 flex items-center justify-center gap-2">
          <button
            type="button"
            onClick={() => setPaused((value) => !value)}
            aria-label={paused || reduced || !autoplay ? t("Play slides") : t("Pause slides")}
            className="h-11 w-11 inline-flex items-center justify-center rounded-full border border-border bg-background"
          >
            {paused || reduced || !autoplay ? <Play className="w-4 h-4" /> : <Pause className="w-4 h-4" />}
          </button>
          <button
            type="button"
            onClick={() => goTo(index - 1, true)}
            aria-label={t("Previous slide")}
            className="h-11 w-11 inline-flex items-center justify-center rounded-full border border-border bg-background"
          >
            <ChevronLeft className="w-5 h-5" />
          </button>
          <div className="flex items-center">
            {slides.map((slide, position) => (
              <button
                key={slide.key}
                type="button"
                onClick={() => goTo(position, true)}
                aria-label={t("Slide {number} of {count}: {name}", { number: position + 1, count, name: slide.name })}
                aria-current={position === index ? "true" : undefined}
                className="h-11 w-8 inline-flex items-center justify-center"
              >
                <span
                  className="block h-2.5 rounded-full transition-all"
                  style={{ width: position === index ? 20 : 10, background: accent, opacity: position === index ? 1 : 0.35 }}
                />
              </button>
            ))}
          </div>
          <button
            type="button"
            onClick={() => goTo(index + 1, true)}
            aria-label={t("Next slide")}
            className="h-11 w-11 inline-flex items-center justify-center rounded-full border border-border bg-background"
          >
            <ChevronRight className="w-5 h-5" />
          </button>
        </div>
      )}
      <p className="sr-only" aria-live="polite">
        {announce}
      </p>
    </section>
  );
}
