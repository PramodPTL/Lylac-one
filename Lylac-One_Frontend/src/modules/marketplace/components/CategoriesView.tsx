"use client";
import { ArrowLeft } from "lucide-react";
import { CATEGORIES } from "@/lib/constants/mockData";
import * as Icons from "lucide-react";

// =============== CATEGORIES ===============
export function CategoriesView({ onBack, onNavigate }) {
  return (
    <div className="pb-24 md:pb-8">
      <div className="sticky top-0 z-30 bg-background/95 backdrop-blur-sm border-b border-border">
        <div className="container flex items-center gap-2 py-3">
          <button aria-label="Back"
            onClick={onBack}
            className="p-2 -ml-2 rounded-full hover:bg-muted md:hidden"
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
          <h1 className="text-lg font-bold">All Categories</h1>
        </div>
      </div>
      <div className="container py-4">
        <div className="grid grid-cols-3 sm:grid-cols-4 md:grid-cols-6 gap-4">
          {CATEGORIES.map((c) => {
            const Icon = Icons[c.icon] || Icons.Pill;
            return (
              <button
                key={c.id}
                onClick={() => onNavigate("search")}
                className="flex flex-col items-center gap-2 p-3 rounded-2xl border border-border hover:shadow-card transition bg-card"
              >
                <div
                  className={`w-14 h-14 rounded-xl ${c.color} flex items-center justify-center`}
                >
                  <Icon className="w-6 h-6" />
                </div>
                <span className="text-xs font-semibold text-center">
                  {c.name}
                </span>
              </button>
            );
          })}
        </div>
      </div>
    </div>
  );
}
