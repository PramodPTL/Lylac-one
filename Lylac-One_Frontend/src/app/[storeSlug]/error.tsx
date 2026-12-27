"use client";

import { startTransition } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { Button } from "@/components/ui/button";
import { useT } from "@/i18n/LanguageProvider";

export default function StoreError({ reset }: { error: Error; reset: () => void }) {
  const t = useT();
  const router = useRouter();
  // The failure happened in the server component, so refetch it before resetting.
  const retry = () =>
    startTransition(() => {
      router.refresh();
      reset();
    });
  return (
    <div className="min-h-screen flex flex-col items-center justify-center p-8 text-center">
      <h1 className="text-2xl font-bold">{t("We couldn't load this pharmacy")}</h1>
      <p className="text-muted-foreground mt-2 max-w-sm">
        {t("Something went wrong on our side. Please try again in a moment.")}
      </p>
      <div className="mt-6 flex gap-3">
        <Button size="lg" className="rounded-full" onClick={retry}>
          {t("Try again")}
        </Button>
        <Link href="/">
          <Button size="lg" variant="outline" className="rounded-full">
            {t("Go to home")}
          </Button>
        </Link>
      </div>
    </div>
  );
}
