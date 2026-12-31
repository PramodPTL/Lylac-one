import { company, contactHref, type CompanyFactName } from "../content/company";
import type { LegalDocument } from "../content/legal/types";
import { CompanyFactText } from "./CompanyFactText";

export const FACT_LABELS: Record<CompanyFactName, string> = {
  legalName: "Company",
  address: "Address",
  grievanceOfficer: "Grievance officer",
  phone: "Phone",
  whatsapp: "WhatsApp",
  email: "Email",
  supportHours: "Support hours",
};

/** Company facts as a list of names and values. */
export function FactList({ names }: { names: CompanyFactName[] }) {
  return (
    <dl className="mt-3 space-y-1">
      {names.map((name) => (
        <div key={name} className="sm:flex sm:gap-2">
          <dt className="font-semibold sm:w-44 sm:shrink-0">{FACT_LABELS[name]}</dt>
          <dd>
            <CompanyFactText
              fact={company[name]}
              href={name === "phone" || name === "whatsapp" || name === "email" ? contactHref(name) : null}
            />
          </dd>
        </div>
      ))}
    </dl>
  );
}

/** One legal document, with a clear note while a lawyer has not checked it. */
export function PolicyDocument({ document }: { document: LegalDocument }) {
  const updated = new Date(`${document.updated}T00:00:00Z`).toLocaleDateString("en-IN", { day: "numeric", month: "long", year: "numeric", timeZone: "UTC" });
  return (
    <article className="container max-w-3xl py-10 md:py-16">
      <h1 className="text-3xl font-extrabold tracking-tight text-balance md:text-4xl">{document.title}</h1>
      <p className="mt-3 text-lg text-muted-foreground">{document.summary}</p>
      <p className="mt-3 text-sm text-muted-foreground">Last changed on {updated}</p>
      {!document.reviewed && (
        <p role="note" className="mt-6 rounded-xl border border-border bg-muted p-4 font-semibold">
          Draft, to be reviewed by a lawyer
        </p>
      )}
      {document.sections.map((section) => (
        <section key={section.heading} className="mt-8">
          <h2 className="text-xl font-bold">{section.heading}</h2>
          {section.paragraphs?.map((text) => <p key={text} className="mt-2 leading-relaxed">{text}</p>)}
          {section.list && (
            <ul className="mt-2 list-disc space-y-1.5 pl-5 leading-relaxed">
              {section.list.map((text) => <li key={text}>{text}</li>)}
            </ul>
          )}
          {section.facts && <FactList names={section.facts} />}
        </section>
      ))}
    </article>
  );
}
