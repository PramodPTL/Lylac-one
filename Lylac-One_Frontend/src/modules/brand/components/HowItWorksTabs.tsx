"use client";

import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { CUSTOMER_STEPS, PHARMACY_STEPS } from "../content/howItWorks";
import { StepList } from "./StepList";

/** Ordering and joining, one tab each. Both are in the page's HTML, so search engines read both. */
export function HowItWorksTabs() {
  return (
    <Tabs defaultValue="customers">
      <TabsList className="h-auto">
        <TabsTrigger value="customers" className="px-4 py-2.5 text-base">For customers</TabsTrigger>
        <TabsTrigger value="pharmacies" className="px-4 py-2.5 text-base">For pharmacies</TabsTrigger>
      </TabsList>
      <TabsContent value="customers" forceMount className="mt-8 data-[state=inactive]:hidden">
        <h2 className="mb-6 text-2xl font-bold">Order from your pharmacy</h2>
        <StepList steps={CUSTOMER_STEPS} />
      </TabsContent>
      <TabsContent value="pharmacies" forceMount className="mt-8 data-[state=inactive]:hidden">
        <h2 className="mb-6 text-2xl font-bold">Put your pharmacy online</h2>
        <StepList steps={PHARMACY_STEPS} />
      </TabsContent>
    </Tabs>
  );
}
