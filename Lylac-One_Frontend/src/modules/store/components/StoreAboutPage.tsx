"use client";

import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { Clock, Mail, MapPin, MessageCircle, PhoneCall, ShieldCheck } from "lucide-react";
import { storePaths } from "@/lib/storeSlug";
import { offeredMethods, paymentLabel } from "@/modules/order/lib/checkout";
import { listPaymentMethods } from "@/modules/order/services/order.service";
import { useStoreShell } from "./StoreShell";
import { OpenNowText, WeeklyHoursTable } from "./StoreHours";
import { SaveStoreButton } from "@/modules/saved/components/SaveStoreButton";
import { StoreReviewsBlock } from "@/modules/reviews/components/StoreReviewsBlock";
import { useT } from "@/i18n/LanguageProvider";

const pastDate = (value: string | null | undefined) => {
  if (!value) return false;
  const date = new Date(value);
  return !Number.isNaN(date.getTime()) && date.getTime() < Date.now();
};

/**
 * One pharmacy's public information on one page (customer frontend 6.8): description, licences,
 * address and map, contact, weekly hours with open now, delivery, payment methods, policies and
 * pages. Only what the store set is shown (ADR 0014); nothing is filled in.
 */
export function StoreAboutPage() {
  const t = useT();
  const { store, brand, details, theme, saved, toggleSave } = useStoreShell();
  const payments = useQuery({ queryKey: ["store-payment-methods", store.code], queryFn: () => listPaymentMethods(store.code) });
  const methods = offeredMethods(payments.data).map((method) => t(paymentLabel(method).label));
  const content = store.content;
  const licences = [
    [t("Pharmacy licence"), store.pharmacyLicenseNumber],
    [t("Drug licence"), details.drugLicenseNumber],
    [t("GST number"), details.gstNumber],
    [t("FSSAI licence"), details.fssaiNumber],
  ].filter(([, value]) => value);
  const mapQuery =
    store.latitude != null && store.longitude != null ? `${store.latitude},${store.longitude}` : store.address || "";
  const phone = brand.contact;
  const whatsapp = (brand.whatsapp || "").replace(/[^0-9]/g, "");
  const zones = content.deliveryZones || [];

  return (
    <main className="container py-8 max-w-4xl">
      <nav aria-label={t("Breadcrumb")} className="text-sm text-muted-foreground mb-4">
        <Link href={storePaths.home(store.slug)} className="hover:underline">
          {store.name}
        </Link>{" "}
        / <span className="text-foreground">{t("Store information")}</span>
      </nav>
      <h1 className="text-2xl md:text-3xl font-extrabold">{t("About {name}", { name: store.name })}</h1>
      {details.verified && (
        <p className="mt-2 inline-flex items-center gap-1.5 text-sm font-semibold">
          <ShieldCheck className="w-4 h-4" style={{ color: theme.primary }} aria-hidden /> {" "}{t("Verified pharmacy")}
        </p>
      )}
      <div className="mt-4"><SaveStoreButton name={store.name} saved={saved} onToggle={toggleSave} /></div>
      {store.description && <p className="mt-4 text-muted-foreground whitespace-pre-line">{store.description}</p>}

      <div className="mt-8 grid gap-6 md:grid-cols-2">
        <section aria-labelledby="about-contact" className="rounded-2xl border p-5">
          <h2 id="about-contact" className="text-lg font-bold mb-3">
            {t("Contact the pharmacy")}
          </h2>
          <ul className="space-y-3 text-sm">
            {store.address && (
              <li className="flex gap-2">
                <MapPin className="w-4 h-4 mt-0.5 shrink-0" aria-hidden />
                <span>
                  {store.address}
                  {mapQuery && (
                    <>
                      {" "}
                      <a
                        href={`https://maps.google.com/?q=${encodeURIComponent(mapQuery)}`}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="underline font-semibold"
                      >
                        {t("Open in maps")}
                      </a>
                    </>
                  )}
                </span>
              </li>
            )}
            {phone && (
              <li className="flex gap-2">
                <PhoneCall className="w-4 h-4 mt-0.5 shrink-0" aria-hidden />
                <a href={`tel:${phone.replace(/\s+/g, "")}`} className="underline font-semibold">
                  {t("Call {phone}", { phone })}
                </a>
              </li>
            )}
            {whatsapp && (
              <li className="flex gap-2">
                <MessageCircle className="w-4 h-4 mt-0.5 shrink-0" aria-hidden />
                <a href={`https://wa.me/${whatsapp}`} target="_blank" rel="noopener noreferrer" className="underline font-semibold">
                  {t("Message on WhatsApp")}
                </a>
              </li>
            )}
            {store.supportEmail && (
              <li className="flex gap-2">
                <Mail className="w-4 h-4 mt-0.5 shrink-0" aria-hidden />
                <a href={`mailto:${store.supportEmail}`} className="underline font-semibold">
                  {store.supportEmail}
                </a>
              </li>
            )}
            {!store.address && !phone && !whatsapp && !store.supportEmail && (
              <li className="text-muted-foreground">{t("{name} has not added contact details yet.", { name: store.name })}</li>
            )}
          </ul>
        </section>

        <section aria-labelledby="about-hours" className="rounded-2xl border p-5">
          <h2 id="about-hours" className="text-lg font-bold mb-1 flex items-center gap-2">
            <Clock className="w-4 h-4" aria-hidden /> {" "}{t("Opening hours")}
          </h2>
          <p className="text-xs text-muted-foreground mb-2">{t("Times are India time.")}</p>
          <OpenNowText hours={store.hoursList} className="block text-sm font-semibold mb-2" />
          {store.hoursList?.length ? (
            <WeeklyHoursTable hours={store.hoursList} />
          ) : (
            <p className="text-sm text-muted-foreground">{t("{name} has not added opening hours yet.", { name: store.name })}</p>
          )}
        </section>

        {licences.length > 0 && (
          <section aria-labelledby="about-licences" className="rounded-2xl border p-5">
            <h2 id="about-licences" className="text-lg font-bold mb-3">
              {t("Licences")}
            </h2>
            <dl className="space-y-2 text-sm">
              {licences.map(([label, value]) => (
                <div key={label}>
                  <dt className="font-semibold">{label}</dt>
                  <dd className="text-muted-foreground">{value}</dd>
                </div>
              ))}
              {details.licenseExpiryDate && (
                <div>
                  <dt className="font-semibold">{t("Licence valid until")}</dt>
                  <dd className="text-muted-foreground">
                    {details.licenseExpiryDate}
                    {pastDate(details.licenseExpiryDate) && t(" (this date has passed)")}
                  </dd>
                </div>
              )}
            </dl>
          </section>
        )}

        <section aria-labelledby="about-delivery" className="rounded-2xl border p-5">
          <h2 id="about-delivery" className="text-lg font-bold mb-3">
            {t("Delivery and payment")}
          </h2>
          <ul className="space-y-2 text-sm">
            {details.deliveryEnabled === false && <li>{t("{name} does not deliver at the moment.", { name: store.name })}</li>}
            {details.pickupEnabled && <li>{t("You can collect your order from the pharmacy.")}</li>}
            {details.minimumOrder != null && <li>{t("Smallest order: ₹{minimumOrder}", { minimumOrder: details.minimumOrder })}</li>}
            {details.freeDeliveryAbove != null && <li>{t("Free delivery above ₹{freeDeliveryAbove}", { freeDeliveryAbove: details.freeDeliveryAbove })}</li>}
            {methods.length > 0 && <li>{t("Ways to pay: {value}", { value: methods.join(", ") })}</li>}
          </ul>
          {zones.length > 0 && (
            <>
              <h3 className="text-sm font-semibold mt-4 mb-2">{t("Delivery areas")}</h3>
              <ul className="text-sm space-y-1">
                {zones.map((zone) => (
                  <li key={zone.id || zone.zoneName || zone.postalCode}>
                    {[zone.zoneName || zone.postalCode, zone.deliveryCharge != null ? `₹${zone.deliveryCharge}` : null]
                      .filter(Boolean)
                      .join(" · ")}
                  </li>
                ))}
              </ul>
            </>
          )}
        </section>
      </div>

      {((content.policies || []).length > 0 || (content.pages || []).length > 0) && (
        <section aria-labelledby="about-policies" className="mt-8">
          <h2 id="about-policies" className="text-lg font-bold mb-3">
            {t("Policies and pages")}
          </h2>
          <div className="space-y-4">
            {(content.policies || []).map((policy) => (
              <article key={`policy-${policy.id || policy.policyType || policy.title}`} className="rounded-2xl border p-5">
                <h3 className="font-bold">{policy.title || policy.policyType}</h3>
                {policy.content && (
                  <p className="text-sm text-muted-foreground mt-2 whitespace-pre-line">{policy.content}</p>
                )}
              </article>
            ))}
          </div>
          {(content.pages || []).length > 0 && (
            <ul className="mt-4 flex flex-wrap gap-3 text-sm">
              {(content.pages || []).map((page) => (
                <li key={`page-${page.id || page.slug || page.title}`} className="rounded-full border px-3 py-1">
                  {page.title || page.slug}
                </li>
              ))}
            </ul>
          )}
        </section>
      )}
      <StoreReviewsBlock storeCode={store.code} storeName={store.name} />
    </main>
  );
}
