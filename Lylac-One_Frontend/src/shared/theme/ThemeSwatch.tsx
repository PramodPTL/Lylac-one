import { themeById, type ThemeId } from "./themes";

/** A small picture of a theme: its page colour with its main colour inside, as in the admin's picker. */
export function ThemeSwatch({ id, className = "" }: { id: ThemeId; className?: string }) {
  const { palette } = themeById(id);
  return (
    <span
      aria-hidden="true"
      className={`inline-flex h-5 w-8 shrink-0 items-center justify-center rounded-md border ${className}`}
      style={{ background: palette.bg, borderColor: palette.inputBorder }}
    >
      <span className="block h-2.5 w-3.5 rounded-sm" style={{ background: palette.primary }} />
    </span>
  );
}
