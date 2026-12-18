"use client";
import { useState } from "react";
import { ArrowLeft } from "lucide-react";
import { Input } from "@/components/ui/input";
import { PHARMACIES } from "@/lib/constants/mockData";

// =============== ALL PHARMACIES ===============
export function AllPharmaciesView({ onBack, onOpenStore }) {
  const [q, setQ] = useState("");
  const [sort, setSort] = useState("distance");
  const pharmacies = [...PHARMACIES]
    .filter((p) => !q || p.name.toLowerCase().includes(q.toLowerCase()))
    .sort((a, b) => {
      if (sort === "rating") return b.rating - a.rating;
      if (sort === "delivery")
        return parseInt(a.deliveryTime) - parseInt(b.deliveryTime);
      return parseFloat(a.distance) - parseFloat(b.distance);
    });
  const { StoreCard } = require("../../store/components/Cards");
  return (
    <div className="pb-24 md:pb-8">
      <div className="sticky top-0 z-30 bg-background/95 backdrop-blur-sm border-b border-border">
        <div className="container flex items-center gap-2 py-3">
          <button aria-label="Back"
            onClick={onBack}
            className="p-2 -ml-2 rounded-full hover:bg-muted"
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
          <h1 className="text-lg font-bold flex-1">Nearby Pharmacies</h1>
        </div>
        <div className="container pb-3 flex gap-2">
          <Input
            value={q}
            onChange={(e) => setQ(e.target.value)}
            placeholder="Search pharmacies…"
            className="h-10 rounded-full flex-1"
          />
          <select
            value={sort}
            onChange={(e) => setSort(e.target.value)}
            className="h-10 rounded-full px-3 border border-border bg-background text-sm"
          >
            <option value="distance">Nearest</option>
            <option value="rating">Highest Rated</option>
            <option value="delivery">Fastest Delivery</option>
          </select>
        </div>
      </div>
      <div className="container py-4">
        <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-4 gap-4">
          {pharmacies.map((p) => (
            <StoreCard key={p.id} store={p} onClick={() => onOpenStore(p.id)} />
          ))}
        </div>
      </div>
    </div>
  );
}
