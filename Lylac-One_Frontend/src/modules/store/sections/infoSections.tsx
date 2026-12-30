"use client";

// The store information sections, moved here from StoreInformationSections.tsx unchanged
// (storefront plan R1a): features, the store's details and policies, and the end of the page.

import { StoreImage } from "@/modules/store/components/StoreImage";
import Link from "next/link";
import { storePaths } from "@/lib/storeSlug";
import { OpenNowText } from "@/modules/store/components/StoreHours";
import { useState } from "react";
import {
  Clock,
  ExternalLink,
  MapPin,
  MessageCircle,
  Phone,
  PhoneCall,
  Send,
  ShieldCheck,
  Sparkles,
} from "lucide-react";
import { NamedIcon } from "@/shared/components/NamedIcon";
import { SOCIAL_ICONS } from "@/lib/socialIcons";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { previewScreensOn } from "@/lib/previewScreens";
import type { LucideIcon } from "lucide-react";
import { parseSectionSettings } from "../lib/storeExperience";
import type {
  ConfigRecord,
  StoreBrand,
  StoreContent,
  StoreDetails,
  StoreFeature,
  StoreInfo,
  StoreTheme,
} from "../lib/storeExperience";
import { SectionTitle } from "./common";
import type { HomeContext } from "./context";
import { whatsappHref } from "../lib/typedLink";
import { useT } from "@/i18n/LanguageProvider";

export function FeaturesSection({ ctx }: { ctx: HomeContext }) {
  const t = useT();
  const { store, brand, theme } = ctx;
  const content = ctx.content;
  const homepageSections = content.homepageSections || [];
  const featureSection = homepageSections.find(
    (section) => section.sectionType?.toUpperCase() === "FEATURES",
  );
  const configuredFeatures = parseSectionSettings(
    featureSection?.configuration,
  ).features;
  const features: StoreFeature[] = Array.isArray(configuredFeatures)
    ? configuredFeatures.map((feature: string | StoreFeature) =>
        typeof feature === "string"
          ? { title: feature, desc: "", icon: "Sparkles" }
          : feature,
      )
    : brand.whyChoose || [];
  return (
    <>
      {features.length > 0 && (
        <section className="container mt-14">
          <SectionTitle
            title={featureSection?.title || t("Why choose {name}?", { name: store.name })}
            subtitle={
              featureSection?.subtitle ||
              (brand.yearsInBusiness
                ? t("{yearsInBusiness} years of serving your community", { yearsInBusiness: brand.yearsInBusiness })
                : undefined)
            }
            theme={theme}
          />
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
            {features.map((item, index) => {
            return (
              <Card
                key={`${item.title}-${index}`}
                className="p-5 text-center hover:shadow-card transition"
              >
                <div
                  className="w-14 h-14 mx-auto rounded-2xl flex items-center justify-center mb-3"
                  style={{ background: theme.accent, color: theme.primary }}
                >
                  <NamedIcon name={item.icon} fallback={Sparkles} className="w-6 h-6" />
                </div>
                <div className="font-bold">{item.title}</div>
                <div className="text-xs text-muted-foreground mt-1">
                  {item.desc}
                </div>
              </Card>
            );
          })}
          </div>
        </section>
      )}
    </>
  );
}

export const STORE_INFO_PARTS = ["about", "contact", "hours", "licences", "policies"] as const;
export type StoreInfoPart = (typeof STORE_INFO_PARTS)[number];

/**
 * The store's own information. `show` picks the parts an arranged store chose (storefront plan
 * §7.2, STORE_INFO); without it every part shows, as on today's page.
 */
export function StoreInfoSection({ ctx, show }: { ctx: HomeContext; show?: readonly StoreInfoPart[] }) {
  const t = useT();
  const { store, brand, details, theme, paymentMethods = [] } = ctx;
  const shows = (part: StoreInfoPart) => !show || show.includes(part);
  const content = ctx.content;
  // A picture that cannot be loaded is treated as no picture, so the layout closes up.
  const [failedImage, setFailedImage] = useState<string | null>(null);
  const aboutPage = content.pages?.find(
    (page) => page.pageType?.toUpperCase() === "ABOUT",
  );
  const contactPage = content.pages?.find(
    (page) => page.pageType?.toUpperCase() === "CONTACT",
  );
  const privacyPages = (content.pages || []).filter(
    (page) => page.pageType?.toUpperCase() !== "ABOUT" &&
      page.pageType?.toUpperCase() !== "CONTACT",
  );
  const standalonePolicies = (content.policies || []).filter(
    (policy) =>
      !privacyPages.some(
        (page) =>
          page.pageType?.toLowerCase() === policy.policyType?.toLowerCase(),
      ),
  );

  const banner = brand.banner === failedImage ? null : brand.banner;
  return (
    <>
      {shows("about") && (
      <section id="about" className="container mt-14">
        <div className="grid md:grid-cols-2 gap-8 items-center">
          <div>
            <div
              className="text-xs uppercase font-bold tracking-wider"
              style={{ color: theme.primary }}
            >
              {t("About {name}", { name: store.name })}
            </div>
            <h2 className="text-2xl md:text-3xl font-extrabold mt-2">
              {aboutPage?.title ||
                (brand.established
                  ? t("Serving since {established}", { established: brand.established })
                  : t("Welcome to {name}", { name: store.name }))}
            </h2>
            <p className="text-sm md:text-base text-muted-foreground mt-3 leading-relaxed">
              {aboutPage?.description || details.description}
            </p>
            <ConfiguredPageSections
              page={aboutPage}
              sections={content.pageSections}
              theme={theme}
            />
          </div>
          {banner && (
          <div className="relative">
            <StoreImage
              src={banner}
              alt={store.name}
              className="rounded-2xl w-full h-72 object-cover shadow-card"
              onFail={() => setFailedImage(banner)}
            />
            {details.verified && (
              <div className="absolute bottom-4 right-4 bg-background rounded-xl px-3 py-2 shadow-lg text-xs">
                <div className="font-bold flex items-center gap-1">
                  <ShieldCheck
                    className="w-3.5 h-3.5"
                    style={{ color: theme.primary }}
                  />{" "}{t("Verified Pharmacy")}
                </div>
                {brand.licenseNo && (
                  <div className="text-muted-foreground mt-0.5">
                    {t("Pharmacy license: {licenseNo}", { licenseNo: brand.licenseNo })}
                  </div>
                )}
                {details.drugLicenseNumber && (
                  <div className="text-muted-foreground mt-0.5">
                    {t("Drug license: {drugLicenseNumber}", { drugLicenseNumber: details.drugLicenseNumber })}
                  </div>
                )}
                {details.gstNumber && (
                  <div className="text-muted-foreground mt-0.5">
                    {t("GST: {gstNumber}", { gstNumber: details.gstNumber })}
                  </div>
                )}
                {details.licenseExpiryDate && (
                  <div className="text-muted-foreground mt-0.5">
                    {t("License expires: {licenseExpiryDate}", { licenseExpiryDate: details.licenseExpiryDate })}
                  </div>
                )}
              </div>
            )}
          </div>
          )}
        </div>
      </section>
      )}

      {shows("contact") && (
      <section id="contact" className="container mt-14">
        <SectionTitle
          title={contactPage?.title || t("Visit us or get in touch")}
          subtitle={contactPage?.description || t("We are here to help")}
          theme={theme}
        />
        <div className="grid md:grid-cols-2 gap-4">
          <Card className="min-w-0 p-5 space-y-3">
            <ContactRow
              icon={MapPin}
              label={t("Address")}
              value={
                [
                  store.address,
                  details.deliveryRadius !== t("Not specified") && t("Delivery radius {distance}", { distance: details.deliveryRadius }),
                ]
                  .filter(Boolean)
                  .join(" · ") || t("Address not provided")
              }
              color={theme.primary}
            />
            {shows("hours") && store.hours && (
              <ContactRow
                icon={Clock}
                label={t("Store Hours")}
                value={store.hours}
                color={theme.primary}
              />
            )}
            {shows("hours") && <OpenNowText hours={store.hoursList} className="block text-sm font-semibold" />}
            {shows("licences") && (
              <Link href={storePaths.about(store.slug)} className="inline-block text-sm font-semibold underline">
                {t("Store information, hours and licences")}
              </Link>
            )}
            {brand.contact && (
              <ContactRow
                icon={PhoneCall}
                label={t("Call")}
                value={brand.contact}
                color={theme.primary}
                href={`tel:${brand.contact}`}
              />
            )}
            {brand.whatsapp && (
              <ContactRow
                icon={MessageCircle}
                label={t("WhatsApp")}
                value={brand.whatsapp}
                color={theme.primary}
                href={whatsappHref(brand.whatsapp, store.name)}
              />
            )}
            {store.supportEmail && (
              <ContactRow
                icon={Send}
                label={t("Email")}
                value={store.supportEmail}
                color={theme.primary}
                href={`mailto:${store.supportEmail}`}
              />
            )}
            <div className="flex flex-wrap gap-2 pt-2">
              {details.minimumOrder != null && (
                <InfoBadge
                  text={t("Minimum order ₹{minimumOrder}", { minimumOrder: details.minimumOrder })}
                  theme={theme}
                />
              )}
              {details.deliveryCharge != null && (
                <InfoBadge
                  text={t("Delivery ₹{deliveryCharge}", { deliveryCharge: details.deliveryCharge })}
                  theme={theme}
                />
              )}
              {details.freeDeliveryAbove != null && (
                <InfoBadge
                  text={t("Free delivery above ₹{freeDeliveryAbove}", { freeDeliveryAbove: details.freeDeliveryAbove })}
                  theme={theme}
                />
              )}
              {details.pickupEnabled && (
                <InfoBadge text={t("Store pickup available")} theme={theme} />
              )}
              {details.sameDayDelivery && (
                <InfoBadge text={t("Same-day delivery")} theme={theme} />
              )}
              {details.expressDelivery && (
                <InfoBadge text={t("Express delivery")} theme={theme} />
              )}
              {paymentMethods.length > 0 && (
                <InfoBadge
                  text={t("Payments: {value}", { value: paymentMethods.join(", ") })}
                  theme={theme}
                />
              )}
              {details.deliveryEnabled === false && (
                <InfoBadge text={t("Delivery unavailable")} theme={theme} />
              )}
            </div>
            {content.deliveryZones?.length > 0 && (
              <div className="pt-3 border-t border-border">
                <div className="text-xs uppercase font-bold text-muted-foreground mb-2">
                  {t("Delivery areas")}
                </div>
                <div className="flex flex-wrap gap-2">
                  {content.deliveryZones.map((zone) => (
                    <InfoBadge
                      key={zone.id || zone.zoneName}
                      text={[
                        zone.zoneName || zone.postalCode,
                        zone.deliveryCharge != null
                          ? `₹${zone.deliveryCharge}`
                          : null,
                      ]
                        .filter(Boolean)
                        .join(" · ")}
                      theme={theme}
                    />
                  ))}
                </div>
              </div>
            )}
            {/* The message box sends nothing yet, so it shows only with preview screens on (plan module 7.4). */}
            {previewScreensOn() && (
              <div className="pt-3 border-t border-border">
                <div className="text-xs text-muted-foreground mb-2 font-semibold uppercase">
                  {t("Send us a message")}
                </div>
                <div className="flex gap-2">
                  <Input placeholder={t("Your message...")} aria-label={t("Your message")} className="h-10" />
                  <Button
                    aria-label={t("Send message")}
                    className="rounded-full text-white h-10 px-4"
                    style={{ background: theme.primary, color: theme.onPrimary }}
                  >
                    <Send className="w-4 h-4" />
                  </Button>
                </div>
              </div>
            )}
          </Card>
          <Card className="min-w-0 overflow-hidden">
            <div
              className="relative h-72 md:h-full min-h-[280px] flex items-center justify-center"
              style={{ background: theme.accent }}
            >
              <div className="flex flex-col items-center">
                <div
                  className="w-10 h-10 rounded-full flex items-center justify-center shadow-glow"
                  style={{ background: theme.primary }}
                >
                  <MapPin className="w-5 h-5 text-white" />
                </div>
                <div
                  className="mt-2 bg-background px-3 py-1.5 rounded-full text-xs font-bold shadow-sm"
                  style={{ color: theme.primary }}
                >
                  {store.name}
                </div>
              </div>
              <a
                href={`https://maps.google.com/?q=${encodeURIComponent(
                  store.latitude != null && store.longitude != null
                    ? `${store.latitude},${store.longitude}`
                    : store.address,
                )}`}
                target="_blank"
                rel="noreferrer"
                className="absolute bottom-3 right-3 bg-background rounded-full px-3 py-1.5 text-xs font-semibold shadow-sm inline-flex items-center gap-1 hover:shadow-md"
              >
                <ExternalLink className="w-3 h-3" /> {" "}{t("Directions")}
              </a>
            </div>
          </Card>
        </div>
        <ConfiguredPageSections
          page={contactPage}
          sections={content.pageSections}
          theme={theme}
        />
      </section>
      )}

      {shows("policies") && privacyPages.map((page) => (
        <section
          key={page.id || page.slug}
          id={page.slug}
          className="container mt-14"
        >
          <SectionTitle
            title={page.title || page.pageType}
            subtitle={page.description}
            theme={theme}
          />
          <ConfiguredPageSections
            page={page}
            sections={content.pageSections}
            theme={theme}
          />
          {(content.policies || [])
            .filter(
              (policy) =>
                policy.policyType?.toLowerCase() ===
                page.pageType?.toLowerCase(),
            )
            .map((policy) => (
              <Card key={policy.id || policy.policyType} className="p-5 mt-3">
                <h3 className="font-bold">{policy.title || page.title}</h3>
                <p className="text-sm text-muted-foreground mt-2 whitespace-pre-line">
                  {policy.content}
                </p>
              </Card>
            ))}
        </section>
      ))}

      {shows("policies") && standalonePolicies.length > 0 && (
        <section className="container mt-14">
          <SectionTitle title={t("Store policies")} subtitle={undefined} theme={theme} />
          <div className="grid md:grid-cols-2 gap-4">
            {standalonePolicies.map((policy) => (
              <Card key={policy.id || policy.policyType} className="p-5">
                <h3 className="font-bold">{policy.title || policy.policyType}</h3>
                <p className="text-sm text-muted-foreground mt-2 whitespace-pre-line">
                  {policy.content}
                </p>
              </Card>
            ))}
          </div>
        </section>
      )}
    </>
  );
}

/** The end of every store home page: "can't find it?" and the footer. Not a section. */
export function StorePageEnd({ ctx }: { ctx: HomeContext }) {
  const { store, brand, details, theme, onScroll, onMarketplace, onSearchAll, onNotify } = ctx;
  const content = ctx.content;
  return (
    <>
      <section className="container mt-14">
        <NotFoundBlock
          store={store}
          theme={theme}
          onSearchAll={onSearchAll}
          onNotify={onNotify}
        />
      </section>
      <StoreFooter
        store={store}
        brand={brand}
        details={details}
        content={content}
        theme={theme}
        onMarketplace={onMarketplace}
        onScroll={onScroll}
      />
    </>
  );
}

function ConfiguredPageSections({
  page,
  sections = [],
  theme,
}: {
  page: ConfigRecord | undefined;
  sections?: ConfigRecord[];
  theme: StoreTheme;
}) {
  if (!page) return null;
  const pageSections = sections
    .filter(
      (section) =>
        String(section.pageId) === String(page.id) && section.active !== false,
    )
    .sort((left, right) => (left.displayOrder || 0) - (right.displayOrder || 0));
  if (!pageSections.length) return null;
  return (
    <div className="mt-5 space-y-3">
      {pageSections.map((section) => (
        <Card
          key={section.id || `${section.sectionType}-${section.displayOrder}`}
          className="overflow-hidden"
        >
          {section.imageUrl && (
            <img
              src={section.imageUrl}
              loading="lazy"
              alt={section.title || page.title}
              className="w-full max-h-64 object-cover"
              onError={(event) => {
                event.currentTarget.style.display = "none";
              }}
            />
          )}
          <div className="p-4">
            {section.title && (
              <h3 className="font-bold" style={{ color: theme.primary }}>
                {section.title}
              </h3>
            )}
            {section.subtitle && (
              <p className="text-sm font-medium mt-1">{section.subtitle}</p>
            )}
            {section.content && (
              <p className="text-sm text-muted-foreground mt-2 whitespace-pre-line">
                {section.content}
              </p>
            )}
          </div>
        </Card>
      ))}
    </div>
  );
}
function InfoBadge({ text, theme }: { text: string; theme: StoreTheme }) {
  return (
    <span
      className="rounded-full px-3 py-1 text-xs font-semibold"
      style={{ color: theme.primary, background: theme.accent }}
    >
      {text}
    </span>
  );
}
function ContactRow({
  icon: Icon,
  label,
  value,
  color,
  href,
}: {
  icon: LucideIcon;
  label: string;
  value: string;
  color: string;
  href?: string;
}) {
  const Wrapper = href ? "a" : "div";
  return (
    <Wrapper
      href={href}
      target={href?.startsWith("http") ? "_blank" : undefined}
      rel="noreferrer"
      className="flex items-start gap-3 p-2 rounded-lg hover:bg-muted/50 transition"
    >
      <div
        className="w-9 h-9 rounded-lg flex items-center justify-center shrink-0"
        style={{ background: `${color}20`, color }}
      >
        <Icon className="w-4 h-4" />
      </div>
      <div className="min-w-0">
        <div className="text-xs uppercase font-bold text-muted-foreground">
          {label}
        </div>
        <div className="text-sm font-medium truncate">{value}</div>
      </div>
    </Wrapper>
  );
}
function NotFoundBlock({
  store,
  theme,
  onSearchAll,
  onNotify,
}: {
  store: StoreInfo;
  theme: StoreTheme;
  onSearchAll: () => void;
  onNotify: () => void;
}) {
  const t = useT();
  return (
    <div
      className="rounded-2xl p-6 md:p-8 text-center"
      style={{ background: theme.accent }}
    >
      <div className="text-5xl mb-3">🔍</div>
      <h2 className="text-xl md:text-2xl font-bold">
        {t("Can't find your medicine at {name}?", { name: store.name })}
      </h2>
      <p className="text-sm text-muted-foreground mt-2 max-w-lg mx-auto">
        {t("Ask the pharmacy whether they can get it for you, or search other pharmacies on Lylac-One.")}
      </p>
      <div className="mt-5 flex flex-col sm:flex-row gap-2 justify-center">
        {/* Nothing records the request yet, so it is offered only with preview screens on. */}
        {previewScreensOn() && (
        <Button
          size="lg"
          onClick={onNotify}
          className="rounded-full text-white font-semibold"
          style={{ background: theme.primary, color: theme.onPrimary }}
        >
          <Sparkles className="w-4 h-4 mr-2" /> {" "}{t("Notify me when available")}
        </Button>
        )}
        <Button
          size="lg"
          variant="outline"
          onClick={onSearchAll}
          className="rounded-full font-semibold border-2"
          style={{ borderColor: theme.primary, color: theme.primary }}
        >
          {t("Search across all Lylac-One pharmacies")}
        </Button>
      </div>
    </div>
  );
}
function StoreFooter({
  store,
  brand,
  details,
  content,
  theme,
  onMarketplace,
  onScroll,
}: {
  store: StoreInfo;
  brand: StoreBrand;
  details: StoreDetails;
  content: StoreContent;
  theme: StoreTheme;
  onMarketplace: () => void;
  onScroll: (id: string) => void;
}) {
  const t = useT();
  // Only what the store has set up (plan module 4.6): no sample policy names.
  const policyLinks = content.policies;
  const socialLinks =
    content.socialLinks?.filter((link) => link.active !== false && link.url) ||
    [];
  return (
    <footer className="mt-14 text-white" style={{ background: theme.dark, color: theme.onDark }}>
      <div className="container py-10 grid md:grid-cols-4 gap-8">
        <div className="md:col-span-2">
          <div className="font-bold text-lg">{store.name}</div>
          <div className="text-xs opacity-80 italic">{brand.slogan}</div>
          <p className="text-sm opacity-80 mt-3 max-w-md">
            {details.description}
          </p>
          <div className="mt-4 flex items-center gap-2">
            {socialLinks.length ? (
              socialLinks.map((link) => {
                const platform = link.platform?.toLowerCase() ?? "";
                return (
                  <SocialIcon
                    key={link.id || link.url}
                    icon={Object.prototype.hasOwnProperty.call(SOCIAL_ICONS, platform) ? SOCIAL_ICONS[platform] : ExternalLink}
                    href={link.url!}
                    label={link.platform ? t("{name} on {platform}", { name: store.name, platform: link.platform }) : t("{name} online", { name: store.name })}
                  />
                );
              })
            ) : null}
          </div>
        </div>
        <div>
          <h3 className="font-bold text-sm uppercase mb-3">{t("Store")}</h3>
          <ul className="space-y-2 text-sm opacity-80">
            {store.hours && (
              <li>
                <Clock className="inline w-3.5 h-3.5 mr-2" />
                {store.hours}
              </li>
            )}
            <li>
              <Link href={storePaths.about(store.slug)} className="underline">
                {t("Store information")}
              </Link>
            </li>
            <li>
              <MapPin className="inline w-3.5 h-3.5 mr-2" />
              {store.address}
            </li>
            <li>
              <Phone className="inline w-3.5 h-3.5 mr-2" />
              {brand.contact}
            </li>
          </ul>
        </div>
        <div>
          <h3 className="font-bold text-sm uppercase mb-3">{t("Policies")}</h3>
          <ul className="space-y-2 text-sm opacity-80">
            {policyLinks.map((policy) => (
              <li key={policy.id || policy.policyType || policy.title}>
                {policy.title || policy.policyType}
              </li>
            ))}
            <li onClick={() => onScroll("about")} className="cursor-pointer">
              {t("About Us")}
            </li>
            <li onClick={() => onScroll("contact")} className="cursor-pointer">
              {t("Contact Us")}
            </li>
          </ul>
        </div>
      </div>
      <div className="border-t border-white/10 py-4 text-center text-xs opacity-80">
        <button onClick={onMarketplace}>
          {t.rich("Powered by {name}", { name: <span className="font-bold text-white">Lylac-One</span> })}
        </button>
      </div>
    </footer>
  );
}
function SocialIcon({ icon: Icon, href, label }: { icon: LucideIcon; href: string; label: string }) {
  return (
    <a
      href={href}
      target="_blank"
      rel="noreferrer"
      aria-label={label}
      className="w-9 h-9 rounded-full bg-white/10 hover:bg-white/20 flex items-center justify-center transition"
    >
      <Icon className="w-4 h-4" />
    </a>
  );
}
