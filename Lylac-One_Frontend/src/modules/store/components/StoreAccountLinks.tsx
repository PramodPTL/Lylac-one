"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { User } from "lucide-react";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import type { StoreTheme } from "../lib/storeExperience";
import { useT } from "@/i18n/LanguageProvider";

/**
 * Sign-in and sign-up from a store page. Both open the Lylac-One login, which returns the shopper
 * to the page they left (`next`, checked by safeReturnPath). A signed-in shopper gets their account.
 */
export function StoreAccountLinks({ theme }: { theme: StoreTheme }) {
  const t = useT();
  const router = useRouter();
  const { isAuthed } = useAuth();

  if (isAuthed) {
    return (
      <Link href="/?view=profile" className="p-2 rounded-full hover:bg-muted" aria-label={t("My account")}>
        <User className="w-5 h-5" />
      </Link>
    );
  }

  const open = (mode: "login" | "signup") => {
    const next = window.location.pathname + window.location.search;
    router.push(`/?${new URLSearchParams({ view: "auth", mode, next })}`);
  };

  return (
    <>
      {/* a phone has room for one icon; the login screen offers sign-up as well */}
      <button onClick={() => open("login")} className="sm:hidden p-2 rounded-full hover:bg-muted" aria-label={t("Log in")}>
        <User className="w-5 h-5" />
      </button>
      <button
        onClick={() => open("login")}
        className="hidden sm:block px-3 py-1.5 rounded-full text-sm font-semibold whitespace-nowrap hover:bg-muted"
        style={{ color: theme.primary }}
      >
        {t("Log in")}
      </button>
      <button
        onClick={() => open("signup")}
        className="hidden sm:block px-3 py-1.5 rounded-full text-sm font-semibold whitespace-nowrap text-white hover:opacity-90"
        style={{ background: theme.primary, color: theme.onPrimary }}
      >
        {t("Sign up")}
      </button>
    </>
  );
}
