"use client";

import type { CompanyFact } from "../content/company";
import { SampleLabel } from "./SampleLabel";

/** One fact from content/company.ts: a link when it has one, and a label while it is a sample. */
export function CompanyFactText({ fact, href }: { fact: CompanyFact; href?: string | null }) {
  return (
    <>
      {href ? <a href={href} className="hover:underline">{fact.value}</a> : fact.value}
      {fact.sample && <SampleLabel />}
    </>
  );
}
