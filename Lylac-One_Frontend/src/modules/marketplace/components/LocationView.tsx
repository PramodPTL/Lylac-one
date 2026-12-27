"use client";
import { useState } from "react";
import { ArrowLeft, MapPin, Check, ChevronRight } from "lucide-react";
import { Card } from "@/components/ui/card";
import { toast } from "sonner";
import { PRESET_LOCATIONS, currentPosition, type PickedLocation } from "@/modules/marketplace/location";
import { useT } from "@/i18n/LanguageProvider";

// =============== LOCATION ===============
// Picks the location used for nearby pharmacies (plan module 2.8): the device position,
// or one of the preset areas. currentLocation and the value passed to onSelect are
// PickedLocation objects with latitude and longitude.
export function LocationView({
  onBack,
  currentLocation,
  onSelect,
}: {
  onBack: () => void;
  currentLocation: PickedLocation | null;
  onSelect: (location: PickedLocation) => void;
}) {
  const t = useT();
  const [locating, setLocating] = useState(false);
  const useDevicePosition = async () => {
    setLocating(true);
    try {
      onSelect(await currentPosition());
      toast.success(t("Showing pharmacies near you"));
    } catch (error) {
      toast.error(error instanceof Error ? error.message : t("Your location could not be found."));
    } finally {
      setLocating(false);
    }
  };
  return (
    <div className="pb-24 md:pb-8">
      <div className="sticky top-0 z-30 bg-background/95 backdrop-blur-sm border-b border-border">
        <div className="container flex items-center gap-2 py-3">
          <button aria-label={t("Back")}
            onClick={onBack}
            className="p-2 -ml-2 rounded-full hover:bg-muted"
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
          <h1 className="text-lg font-bold">{t("Select Location")}</h1>
        </div>
      </div>
      <div className="container py-4 max-w-2xl">
        <Card className="p-4 border-primary/30 bg-accent/30">
          <button
            onClick={useDevicePosition}
            disabled={locating}
            className="w-full flex items-center gap-3 text-left disabled:opacity-60"
          >
            <div className="w-10 h-10 rounded-full bg-primary text-white flex items-center justify-center">
              <MapPin className="w-5 h-5" />
            </div>
            <div className="flex-1">
              <div className="font-semibold">{t("Use current location")}</div>
              <div className="text-xs text-muted-foreground">
                {t(locating ? "Finding your location…" : "Your browser asks before sharing it")}
              </div>
            </div>
            <ChevronRight className="w-4 h-4 text-muted-foreground" />
          </button>
        </Card>
        <div className="mt-6">
          <h3 className="text-xs font-bold text-muted-foreground uppercase mb-2">
            {t("Popular Locations")}
          </h3>
          <Card className="divide-y divide-border overflow-hidden">
            {PRESET_LOCATIONS.map((l) => (
              <button
                key={l.label}
                onClick={() => onSelect(l)}
                className="w-full flex items-center gap-3 p-4 hover:bg-muted/50 text-left"
              >
                <MapPin className="w-4 h-4 text-muted-foreground" />
                <span className="flex-1 text-sm">{l.label}</span>
                {l.label === currentLocation?.label && (
                  <Check className="w-4 h-4 text-success" />
                )}
              </button>
            ))}
          </Card>
        </div>
      </div>
    </div>
  );
}
