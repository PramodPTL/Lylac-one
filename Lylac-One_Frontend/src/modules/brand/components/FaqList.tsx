import { ChevronDown } from "lucide-react";
import type { Faq } from "../content/forPharmacies";

/** Questions that open in place. It needs no script: the browser's own details element. */
export function FaqList({ faqs }: { faqs: Faq[] }) {
  return (
    <div className="divide-y rounded-2xl border bg-card">
      {faqs.map((faq) => (
        <details key={faq.question} className="group px-5">
          <summary className="flex cursor-pointer list-none items-center justify-between gap-4 py-4 font-semibold [&::-webkit-details-marker]:hidden">
            {faq.question}
            <ChevronDown aria-hidden className="h-5 w-5 shrink-0 text-muted-foreground transition-transform group-open:rotate-180 motion-reduce:transition-none" />
          </summary>
          <p className="max-w-3xl pb-5 leading-relaxed text-muted-foreground">{faq.answer}</p>
        </details>
      ))}
    </div>
  );
}
