import Link from "next/link";
import { FactList } from "@/modules/brand/components/PolicyDocument";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";
import { BRAND_PAGES } from "@/modules/brand/lib/brandPaths";
import { TicketForm } from "@/modules/support/components/TicketForm";
import { TicketStatus } from "@/modules/support/components/TicketStatus";
import { ticketStart } from "@/modules/support/lib/ticketTopics";

export const generateMetadata = () =>
  brandMetadata({
    title: "Contact",
    description: "Send Lylac-One a question, check your ticket, or find out when to call your pharmacy instead.",
    path: BRAND_PAGES.contact.path,
  });

type Props = { searchParams: Promise<Record<string, string | string[] | undefined>> };

export default async function ContactPage({ searchParams }: Props) {
  const start = ticketStart(await searchParams);
  return (
    <div className="container py-10 md:py-16">
      <h1 className="text-3xl font-extrabold tracking-tight md:text-4xl">Contact</h1>
      <p className="mt-3 max-w-2xl text-lg text-muted-foreground">
        Many answers are in the <Link href={BRAND_PAGES.help.path} className="font-semibold text-foreground underline">help centre</Link>.
      </p>
      <div className="mt-8 grid gap-10 md:grid-cols-2">
        <section>
          <h2 className="text-xl font-bold">A medicine, a delivery or a payment</h2>
          <p className="mt-2 leading-relaxed">
            Call your pharmacy first. Its phone number is on its store page and on{" "}
            <Link href="/?view=orders" className="font-semibold underline">your order</Link>.
          </p>
        </section>
        <section>
          <h2 className="text-xl font-bold">Your account, the website or your store</h2>
          <p className="mt-2 leading-relaxed">Ask Lylac-One. Also when a pharmacy did not solve your problem.</p>
        </section>
      </div>
      <div className="mt-10 grid items-start gap-10 lg:grid-cols-5">
        <section id="ticket" className="scroll-mt-24 lg:col-span-3">
          <h2 className="mb-4 text-2xl font-bold">Send us your question</h2>
          <TicketForm start={start} />
        </section>
        <div className="space-y-10 lg:col-span-2">
          <section id="status" className="scroll-mt-24">
            <h2 className="mb-4 text-2xl font-bold">Check a ticket</h2>
            <TicketStatus />
          </section>
          <section className="rounded-2xl bg-accent p-6">
            <h2 className="text-xl font-bold">Other ways to reach us</h2>
            <FactList names={["phone", "whatsapp", "email", "supportHours", "address"]} />
          </section>
        </div>
      </div>
      <p className="mt-10">
        We cannot tell you which medicine or dose to take. Ask your doctor or pharmacist. In an emergency, call 112.
      </p>
      <p className="mt-2">
        Problem not solved? <Link href={BRAND_PAGES.grievance.path} className="font-semibold underline">Write to the grievance officer</Link>.
      </p>
    </div>
  );
}
