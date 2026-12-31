// The facts about Lylac-One as a company, kept once: the footer, the contact page and the legal
// pages all read them from here (brand site plan, module 1.2).
//
// A value with `sample: true` is a placeholder. Pages show a "Sample" label beside it, and a build
// for a public address stops while any is left (src/config/publicContent.ts). To go live, put the
// real value here and set `sample: false`.

export type CompanyFact = { value: string; sample: boolean };

export const company = {
  legalName: { value: "Lylac-One (sample company name)", sample: true },
  address: { value: "Sample address, Jodhpur, Rajasthan", sample: true },
  grievanceOfficer: { value: "Sample Officer Name", sample: true },
  phone: { value: "+91 00000 00000", sample: true },
  whatsapp: { value: "+91 00000 00000", sample: true },
  email: { value: "support@example.com", sample: true },
  supportHours: { value: "Monday to Saturday, 10 am to 6 pm", sample: true },
} satisfies Record<string, CompanyFact>;

export type CompanyFactName = keyof typeof company;

/** The names of the facts that are still placeholders. */
export function sampleFacts(facts: Record<string, CompanyFact> = company): string[] {
  return Object.entries(facts)
    .filter(([, fact]) => fact.sample)
    .map(([name]) => name);
}

/** The address a phone, WhatsApp or email fact opens; none for a sample, so nobody calls a made-up number. */
export function contactHref(kind: "phone" | "whatsapp" | "email", fact: CompanyFact = company[kind]): string | null {
  if (fact.sample) return null;
  if (kind === "email") return `mailto:${fact.value.trim()}`;
  const digits = fact.value.replace(/\D/g, "");
  return kind === "phone" ? `tel:+${digits}` : `https://wa.me/${digits}`;
}
