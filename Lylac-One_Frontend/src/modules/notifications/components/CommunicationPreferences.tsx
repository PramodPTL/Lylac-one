"use client";

import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Switch } from "@/components/ui/switch";
import { errorMessage } from "@/modules/cart/lib/cartEngine";
import { getPreferences, savePreferences } from "../services/notifications.service";
import { choiceKey, preferencesBody } from "../lib/preferences";
import { useT } from "@/i18n/LanguageProvider";

/**
 * Promotional e-mail choices (customer frontend 5.4, decision D11): one switch for Lylac-One and
 * one for each pharmacy the customer used, all off until they turn one on. The consent wording is
 * a marked placeholder until it is approved. Order e-mails are not affected, and nothing here
 * sends a message.
 */
export function CommunicationPreferences() {
  const t = useT();
  const qc = useQueryClient();
  const shown = useQuery({ queryKey: ["communication-preferences"], queryFn: getPreferences });
  const [switches, setSwitches] = useState<Record<string, boolean>>({});
  const save = useMutation({
    mutationFn: () => savePreferences(preferencesBody(shown.data!, switches)),
    onSuccess: (data) => {
      qc.setQueryData(["communication-preferences"], data);
      setSwitches({});
      toast.success(t("Your choices are saved."));
    },
    onError: (error) => toast.error(errorMessage(error, t("Could not save your choices."))),
  });

  if (shown.isPending) return <p className="text-sm text-muted-foreground" role="status">{t("Loading your choices")}</p>;
  if (shown.isError || !shown.data)
    return (
      <Card className="p-5" role="alert">
        <p className="font-semibold">{t("We could not load your choices.")}</p>
        <Button variant="outline" className="mt-3 rounded-full" onClick={() => shown.refetch()}>
          {t("Try again")}
        </Button>
      </Card>
    );
  const data = shown.data;
  const changed = Object.keys(switches).length > 0;
  return (
    <Card className="p-5 space-y-4">
      <div>
        <h2 className="font-semibold">{t("Offers and news by e-mail")}</h2>
        <p className="text-sm text-muted-foreground mt-1">
          {t("Order e-mails are always sent. These switches are only for offers and news, and they are off until you turn one on.")}
        </p>
      </div>
      <div className="rounded-xl border p-3 text-sm">
        {data.consentTextPlaceholder && (
          <p className="text-xs font-semibold uppercase tracking-wide text-amber-800 dark:text-amber-300">
            {t("Placeholder wording, not yet approved")}
          </p>
        )}
        <p className="mt-1">{data.consentText}</p>
      </div>
      <ul className="divide-y" aria-label={t("Senders")}>
        {data.preferences.map((choice) => {
          const key = choiceKey(choice);
          const on = switches[key] ?? choice.optedIn;
          const sender = choice.store ? choice.store.name || choice.store.code || t("A pharmacy") : "Lylac-One";
          const id = `pref-${key.replace(/[^A-Za-z0-9]/g, "-")}`;
          return (
            <li key={key} className="flex items-center gap-3 py-3">
              <label htmlFor={id} className="flex-1">
                <span className="block font-medium text-sm">{sender}</span>
                <span className="block text-xs text-muted-foreground">
                  {t(choice.store ? "Offers and news from this pharmacy" : "Offers and news from Lylac-One")}
                </span>
              </label>
              <Switch
                id={id}
                checked={on}
                onCheckedChange={(value) =>
                  setSwitches((current) => {
                    const next = { ...current };
                    if (value === choice.optedIn) delete next[key];
                    else next[key] = value;
                    return next;
                  })
                }
              />
            </li>
          );
        })}
      </ul>
      <Button className="rounded-full" disabled={!changed || save.isPending} onClick={() => save.mutate()}>
        {t(save.isPending ? "Saving" : "Save choices")}
      </Button>
    </Card>
  );
}
