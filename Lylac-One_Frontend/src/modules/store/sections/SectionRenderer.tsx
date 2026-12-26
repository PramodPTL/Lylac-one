"use client";

import { Component, Fragment, type ErrorInfo, type ReactNode } from "react";
import type { HomeContext } from "./context";
import type { PlacedSection } from "./layout";
import { sectionComponent } from "./registry";
import { SeenTracker, sectionTarget } from "@/modules/analytics/components/SeenTracker";
import { useStorefrontFeatures } from "@/modules/offers/hooks/useOffers";

const development = process.env.NODE_ENV !== "production";

/** One failed section disappears and never breaks the page (storefront plan §7.7). */
class SectionBoundary extends Component<{ type: string; children: ReactNode }, { failed: boolean }> {
  state = { failed: false };

  static getDerivedStateFromError() {
    return { failed: true };
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    if (development) console.warn(`Home page section ${this.props.type} failed and is hidden`, error, info);
  }

  render() {
    return this.state.failed ? null : this.props.children;
  }
}

/** Draws the home page sections in order, each inside its own error boundary. */
export function SectionRenderer({ sections, ctx }: { sections: PlacedSection[]; ctx: HomeContext }) {
  // a section is counted when seen only while analytics are switched on (storefront plan R6)
  const counting = useStorefrontFeatures().analytics;
  return (
    <>
      {sections.map((section) => {
        const Section = sectionComponent(section.type);
        if (!Section) {
          if (development) console.warn(`Unknown home page section type ${section.type} is skipped`);
          return <Fragment key={section.key} />;
        }
        return (
          <SectionBoundary key={section.key} type={section.type}>
            <SeenTracker store={ctx.store?.code ?? ""} target={sectionTarget(section)} on={counting}>
              <Section ctx={ctx} section={section} />
            </SeenTracker>
          </SectionBoundary>
        );
      })}
    </>
  );
}
