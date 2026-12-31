"use client";

import { Check, Monitor, Palette } from "lucide-react";
import { useEffect, useId, useRef, useState, type KeyboardEvent } from "react";
import { useT } from "@/i18n/LanguageProvider";
import { ThemeSwatch } from "./ThemeSwatch";
import { THEMES, type ThemeChoice } from "./themes";
import { useColourTheme } from "./useColourTheme";

const CHOICES: ThemeChoice[] = [...THEMES.map((theme) => theme.id), "system"];

function useChoiceName() {
  const t = useT();
  return (choice: ThemeChoice) =>
    choice === "system" ? t("System") : t(THEMES.find((theme) => theme.id === choice)?.name ?? "Light");
}

function ChoiceLabel({ choice, name }: { choice: ThemeChoice; name: string }) {
  return (
    <>
      {choice === "system" ? (
        <span aria-hidden className="inline-flex h-5 w-8 shrink-0 items-center justify-center">
          <Monitor className="h-4 w-4" />
        </span>
      ) : (
        <ThemeSwatch id={choice} />
      )}
      <span className="flex-1 text-left">{name}</span>
    </>
  );
}

/**
 * The theme button of a header: a palette that opens the list of themes, as in the admin portal.
 * The arrow keys move through the list, Enter or a click picks, Escape and a click outside close it.
 */
export function ThemeMenu({ buttonClassName = "", align = "right" }: { buttonClassName?: string; align?: "left" | "right" }) {
  const t = useT();
  const nameOf = useChoiceName();
  const [choice, setChoice] = useColourTheme();
  const [open, setOpen] = useState(false);
  const root = useRef<HTMLDivElement>(null);
  const button = useRef<HTMLButtonElement>(null);
  const items = useRef<(HTMLButtonElement | null)[]>([]);
  const menuId = useId();

  useEffect(() => {
    if (!open) return;
    // the current theme takes the focus, so the arrow keys start from it
    items.current[Math.max(0, CHOICES.indexOf(choice))]?.focus();
    const onPointerDown = (event: PointerEvent) => {
      if (!root.current?.contains(event.target as Node)) setOpen(false);
    };
    document.addEventListener("pointerdown", onPointerDown);
    return () => document.removeEventListener("pointerdown", onPointerDown);
    // the focus moves only when the menu opens
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open]);

  const close = () => {
    setOpen(false);
    button.current?.focus();
  };

  const onMenuKey = (event: KeyboardEvent<HTMLDivElement>) => {
    const index = items.current.findIndex((item) => item === document.activeElement);
    const move = (to: number) => {
      event.preventDefault();
      items.current[(to + CHOICES.length) % CHOICES.length]?.focus();
    };
    if (event.key === "ArrowDown") move(index + 1);
    else if (event.key === "ArrowUp") move(index - 1);
    else if (event.key === "Home") move(0);
    else if (event.key === "End") move(CHOICES.length - 1);
    else if (event.key === "Escape") {
      event.preventDefault();
      close();
    } else if (event.key === "Tab") setOpen(false);
  };

  return (
    <div ref={root} className="relative">
      <button
        ref={button}
        type="button"
        aria-haspopup="menu"
        aria-expanded={open}
        aria-controls={open ? menuId : undefined}
        aria-label={`${t("Theme")}: ${nameOf(choice)}`}
        onClick={() => setOpen((value) => !value)}
        className={`relative rounded-full hover:bg-muted ${buttonClassName || "p-2.5"}`}
      >
        <Palette className="h-5 w-5" aria-hidden />
      </button>
      {open && (
        <div
          id={menuId}
          role="menu"
          aria-label={t("Theme")}
          onKeyDown={onMenuKey}
          className={`absolute top-full z-50 mt-1 w-56 rounded-xl border border-border bg-popover p-1.5 text-popover-foreground shadow-lg ${
            align === "right" ? "right-0" : "left-0"
          }`}
        >
          {CHOICES.map((item, index) => {
            const checked = item === choice;
            return (
              <button
                key={item}
                ref={(element) => {
                  items.current[index] = element;
                }}
                type="button"
                role="menuitemradio"
                aria-checked={checked}
                tabIndex={-1}
                onClick={() => {
                  setChoice(item);
                  close();
                }}
                className={`flex w-full items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium outline-none hover:bg-muted focus-visible:bg-muted focus-visible:ring-2 focus-visible:ring-ring ${
                  checked ? "bg-muted" : ""
                } ${item === "system" ? "mt-1 border-t border-border pt-2.5" : ""}`}
              >
                <ChoiceLabel choice={item} name={nameOf(item)} />
                {checked && <Check className="h-4 w-4 text-primary" aria-hidden />}
              </button>
            );
          })}
        </div>
      )}
    </div>
  );
}

/** The themes as a list in a phone menu or drawer, where a pop-up menu would not fit. */
export function ThemeList({ className = "" }: { className?: string }) {
  const t = useT();
  const nameOf = useChoiceName();
  const [choice, setChoice] = useColourTheme();
  const headingId = useId();
  return (
    <div className={className}>
      <h2 className="mb-1 text-sm font-semibold text-muted-foreground" id={headingId}>
        {t("Theme")}
      </h2>
      <div role="radiogroup" aria-labelledby={headingId} className="grid grid-cols-2 gap-1">
        {CHOICES.map((item) => {
          const checked = item === choice;
          return (
            <button
              key={item}
              type="button"
              role="radio"
              aria-checked={checked}
              onClick={() => setChoice(item)}
              className={`flex min-h-11 items-center gap-2 rounded-lg border px-2 text-sm font-medium ${
                checked ? "border-primary bg-muted" : "border-transparent hover:bg-muted"
              }`}
            >
              <ChoiceLabel choice={item} name={nameOf(item)} />
            </button>
          );
        })}
      </div>
    </div>
  );
}
