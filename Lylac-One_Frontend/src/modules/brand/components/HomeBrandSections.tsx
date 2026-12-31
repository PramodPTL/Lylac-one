"use client";

import type { ReactNode } from "react";
import Image from "next/image";
import Link from "next/link";
import { motion } from "framer-motion";
import { Check } from "lucide-react";
import { Button } from "@/components/ui/button";
import { useT } from "@/i18n/LanguageProvider";
import { company } from "../content/company";
import { HOME_REASONS, HOME_SAFETY, HOME_STEPS, homeQuestions, OWNER_BENEFITS } from "../content/homeSections";
import storePicture from "../images/store-page.webp";
import { BRAND_PAGES } from "../lib/brandPaths";
import { CompanyFactText } from "./CompanyFactText";
import { FaqList } from "./FaqList";
import { StepList } from "./StepList";

const heading = "text-2xl font-bold tracking-tight text-balance md:text-3xl";

/** Moves up a little, once, when it comes into view. It is never hidden, so it can be read without script. */
function Band({ className = "", children }: { className?: string; children: ReactNode }) {
  return (
    <section className={className}>
      <motion.div
        className="container py-12 md:py-14"
        initial={{ y: 24 }}
        whileInView={{ y: 0 }}
        viewport={{ once: true, amount: 0.15 }}
        transition={{ duration: 0.4, ease: "easeOut" }}
      >
        {children}
      </motion.div>
    </section>
  );
}

/** Lylac-One's own sections, below the shopping sections of the home page (brand site plan, module 5.1). */
export function HomeBrandSections() {
  const t = useT();
  const translated = (steps: typeof HOME_STEPS) => steps.map((step) => ({ title: t(step.title), text: t(step.text) }));
  return (
    <div className="mt-12 overflow-x-clip">
      <Band className="bg-accent">
        <h2 className={`${heading} mb-6`}>{t("How it works")}</h2>
        <StepList steps={translated(HOME_STEPS)} columns={3} />
        <p className="mt-6">
          <Link href={BRAND_PAGES.howItWorks.path} className="font-semibold underline underline-offset-4">{t("See every step")}</Link>
        </p>
      </Band>

      <Band>
        <h2 className={`${heading} mb-6`}>{t("Why your own pharmacy")}</h2>
        <ul className="grid gap-6 md:grid-cols-3">
          {translated(HOME_REASONS).map((reason) => (
            <li key={reason.title}>
              <h3 className="text-lg font-semibold">{reason.title}</h3>
              <p className="mt-1 text-muted-foreground">{reason.text}</p>
            </li>
          ))}
        </ul>
      </Band>

      <Band className="bg-secondary text-secondary-foreground">
        <div className="grid items-center gap-8 md:grid-cols-2">
          <div>
            <h2 className={heading}>{t("Do you own a pharmacy?")}</h2>
            <p className="mt-3 text-lg">{t("Get your own online store, under your own name.")}</p>
            <ul className="mt-5 space-y-2">
              {OWNER_BENEFITS.map((benefit) => (
                <li key={benefit} className="flex gap-3"><Check aria-hidden className="mt-1 h-5 w-5 shrink-0" />{t(benefit)}</li>
              ))}
            </ul>
            <div className="mt-7 flex flex-wrap items-center gap-x-6 gap-y-3">
              <Button asChild variant="outline" className="h-12 rounded-full bg-background px-7 text-base text-foreground">
                <Link href={BRAND_PAGES.demo.path}>{t("Request a demo")}</Link>
              </Button>
              <Link href={BRAND_PAGES.forPharmacies.path} className="py-3 font-semibold underline underline-offset-4">{t("Why Lylac-One")}</Link>
            </div>
          </div>
          <figure>
            <Image src={storePicture} alt={t("A pharmacy's store page on Lylac-One")} sizes="(min-width: 768px) 50vw, 100vw" className="h-auto w-full rounded-xl border shadow-md" />
            <figcaption className="mt-2 text-sm">{t("The picture shows made-up demo data.")}</figcaption>
          </figure>
        </div>
      </Band>

      <Band>
        <h2 className={heading}>{t("Trust and safety")}</h2>
        <ul className="mt-5 grid gap-3 md:grid-cols-2">
          {HOME_SAFETY.map((point) => (
            <li key={point} className="flex gap-3"><Check aria-hidden className="mt-0.5 h-5 w-5 shrink-0 text-primary" />{t(point)}</li>
          ))}
        </ul>
        <p className="mt-6">
          <Link href={BRAND_PAGES.trust.path} className="font-semibold underline underline-offset-4">{t("More about trust and safety")}</Link>
        </p>
      </Band>

      <Band className="border-t">
        <h2 className={`${heading} mb-6`}>{t("Common questions")}</h2>
        <FaqList faqs={homeQuestions().map(({ question, answer }) => ({ question: t(question), answer: answer.map((part) => t(part)).join(" ") }))} />
      </Band>

      <Band className="bg-accent">
        <h2 className={heading}>{t("Need help?")}</h2>
        <p className="mt-2">{t("Find an answer, or send us your question.")}</p>
        <div className="mt-5 flex flex-wrap items-center gap-x-6 gap-y-3">
          <Button asChild className="h-12 rounded-full px-7 text-base">
            <Link href={BRAND_PAGES.help.path}>{t("Help centre")}</Link>
          </Button>
          <Link href={BRAND_PAGES.contact.path} className="py-3 font-semibold underline underline-offset-4">{t("Contact")}</Link>
        </div>
        <p className="mt-5">{t("Support hours")}: <CompanyFactText fact={company.supportHours} /></p>
      </Band>
    </div>
  );
}
