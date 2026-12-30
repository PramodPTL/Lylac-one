"use client";

import { useState } from "react";
import Link from "next/link";
import { Button } from "@/components/ui/button";
import { BRAND_PAGES } from "../lib/brandPaths";

/** "Did this help?" The answer is not stored; a no leads to the ticket form. */
export function ArticleFeedback() {
  const [helped, setHelped] = useState<boolean | null>(null);
  return (
    <section aria-label="Did this help?" className="mt-10 rounded-2xl bg-accent p-6">
      {helped === null && (
        <div className="flex flex-wrap items-center gap-3">
          <h2 className="mr-2 text-lg font-bold">Did this help?</h2>
          <Button variant="outline" className="h-11 rounded-full px-6" onClick={() => setHelped(true)}>Yes</Button>
          <Button variant="outline" className="h-11 rounded-full px-6" onClick={() => setHelped(false)}>No</Button>
        </div>
      )}
      <p role="status">{helped === true ? "Good to hear." : helped === false ? "Sorry about that. Tell us what is missing, and we will help you." : ""}</p>
      <p className={helped === true ? "hidden" : "mt-3"}>
        <Link href={`${BRAND_PAGES.contact.path}#ticket`} className="font-semibold underline">Send us your question</Link>
      </p>
    </section>
  );
}
