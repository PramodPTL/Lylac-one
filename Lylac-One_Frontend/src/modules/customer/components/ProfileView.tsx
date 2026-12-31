"use client";
import { isScreenAvailable, previewScreensOn } from "@/lib/previewScreens";
import {
  ArrowLeft,
  Upload,
  CreditCard,
  Wallet,
  Package,
  Clock,
  ChevronRight,
  User,
  FileText,
  Bell,
  Heart,
  MapPinned,
  HelpCircle,
  LogOut,
  Settings,
  Percent,
  Users,
  FolderHeart,
  Pill,
  BookOpen,
  Gift,
  Info,
  Shield,
  SlidersHorizontal,
  Award,
  Sparkles,
  Store,
} from "lucide-react";
import { useRouter } from "next/navigation";
import { Card } from "@/components/ui/card";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import type { Navigate } from "@/lib/appNav";
import { AccountDashboard } from "./AccountDashboard";
import { useT } from "@/i18n/LanguageProvider";
import { brandPath, type BrandPage } from "@/modules/brand/lib/brandPaths";

// =============== PROFILE ===============
type ProfileItem = {
  icon: React.ComponentType<{ className?: string }>;
  label: string;
  sub?: string;
  route: string;
  /** The Lylac-One page the item opens; without it, `route` names a screen. */
  page?: BrandPage;
  danger?: boolean;
};

export function ProfileView({ onBack, onNavigate }: { onBack: () => void; onNavigate: Navigate }) {
  const t = useT();
  const router = useRouter();
  const { profile, logout, isAuthed } = useAuth();
  const profileName =
    [profile?.firstName, profile?.lastName].filter(Boolean).join(" ") ||
    t("Your profile");
  const profileEmail =
    profile?.emailAddress || t("Sign in to manage your account");
  const groups: { t: string; items: ProfileItem[] }[] = [
    {
      t: t("Orders & Prescriptions"),
      items: [
        {
          icon: Package,
          label: t("My Orders"),
          sub: t("Your orders and their status"),
          route: "orders",
        },
        {
          icon: Heart,
          label: t("Wishlist"),
          sub: t("Saved medicines"),
          route: "wishlist",
        },
        {
          icon: Store,
          label: t("Saved pharmacies"),
          sub: t("Pharmacies you saved"),
          route: "pharmacies",
        },
        {
          icon: FileText,
          label: "Prescription History",
          sub: "Past uploads",
          route: "prescription-history",
        },
        {
          icon: Upload,
          label: "Uploaded Prescriptions",
          sub: "Manage files",
          route: "uploaded-prescriptions",
        },
        {
          icon: MapPinned,
          label: "Saved Pharmacies",
          sub: "Pharmacies you follow",
          route: "saved-pharmacies",
        },
      ],
    },
    {
      t: "Wallet & Rewards",
      items: [
        {
          icon: Wallet,
          label: "Lylac Wallet",
          sub: "Balance",
          route: "wallet",
        },
        {
          icon: Award,
          label: "Loyalty Points",
          sub: "Points",
          route: "loyalty",
        },
        {
          icon: Percent,
          label: "Coupons & Offers",
          sub: "Your offers",
          route: "coupons",
        },
        {
          icon: Gift,
          label: "Refer & Earn",
          sub: "Invite friends",
          route: "referral",
        },
      ],
    },
    {
      t: t("Account"),
      items: [
        {
          icon: User,
          label: t("Edit Profile"),
          sub: t("Name, email, phone"),
          route: "settings",
        },
        {
          icon: MapPinned,
          label: t("Your addresses"),
          sub: t("Home, work and other addresses"),
          route: "addresses",
        },
        {
          icon: Users,
          label: "Family Members",
          sub: "Profiles",
          route: "family",
        },
        {
          icon: FolderHeart,
          label: "Health Records",
          sub: "Digital vault",
          route: "health-records",
        },
        {
          icon: Bell,
          label: t("Notifications"),
          sub: t("Order updates"),
          route: "notifications",
        },
        {
          icon: Pill,
          label: "Medicine Reminders",
          sub: "Your reminders",
          route: "reminders",
        },
        {
          icon: CreditCard,
          label: "Payment Methods",
          sub: "UPI, cards",
          route: "payment-methods",
        },
      ],
    },
    {
      t: t("Support & More"),
      items: [
        {
          icon: HelpCircle,
          label: t("Help centre"),
          route: "help",
          page: "help",
        },
        {
          icon: Info,
          label: t("Contact"),
          route: "contact",
          page: "contact",
        },
        { icon: Shield, label: t("Privacy"), route: "privacy-policy", page: "privacy" },
        { icon: BookOpen, label: t("Terms"), route: "terms", page: "terms" },
        {
          icon: Sparkles,
          label: t("About"),
          route: "about",
          page: "about",
        },
        {
          icon: Settings,
          label: t("Settings"),
          sub: t("Preferences"),
          route: "settings",
        },
      ],
    },
    {
      t: "",
      items: [{ icon: LogOut, label: t("Logout"), danger: true, route: "logout" }],
    },
  ];

  return (
    <div className="pb-24 md:pb-8">
      <div className="sticky top-0 z-30 bg-background/95 backdrop-blur-sm border-b border-border">
        <div className="container flex items-center gap-2 py-3">
          <button aria-label={t("Back")}
            onClick={onBack}
            className="p-2 -ml-2 rounded-full hover:bg-muted md:hidden"
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
          <h1 className="text-lg font-bold">{t("Profile")}</h1>
        </div>
      </div>
      <div className="container py-4 max-w-3xl">
        <Card className="p-5 gradient-hero text-white">
          <div className="flex items-center gap-4">
            <div className="w-16 h-16 rounded-full bg-white/20 backdrop-blur-sm flex items-center justify-center text-2xl font-bold">
              {(profile?.firstName || profile?.emailAddress || "?").charAt(0).toUpperCase()}
            </div>
            <div className="flex-1">
              <div className="text-xl font-bold">{profileName}</div>
              <div className="text-sm opacity-90">{profileEmail}</div>
              <button
                onClick={() => onNavigate("settings")}
                className="text-xs mt-1 underline opacity-90"
              >
                {t("Edit profile")}
              </button>
            </div>
          </div>
          {/* Invented totals stay hidden until the backend has them (plan module 7.1). */}
          {previewScreensOn() && (
          <div className="grid grid-cols-3 gap-3 mt-5 pt-4 border-t border-white/20">
            <button
              onClick={() => onNavigate("orders")}
              className="text-center"
            >
              <div className="text-lg font-bold">24</div>
              <div className="text-[11px] opacity-90">Orders</div>
            </button>
            <button className="text-center">
              <div className="text-lg font-bold">₹2,450</div>
              <div className="text-[11px] opacity-90">Saved</div>
            </button>
            <button
              onClick={() => onNavigate("profile-sub", "loyalty")}
              className="text-center"
            >
              <div className="text-lg font-bold">1,240</div>
              <div className="text-[11px] opacity-90">Lylac Points</div>
            </button>
          </div>
          )}
        </Card>

        {/* The account home (customer frontend Phase 3a); signed out, a way to sign in. */}
        {isAuthed ? (
          <AccountDashboard profile={profile} onNavigate={onNavigate} />
        ) : (
          <Card className="p-4 mt-4 text-sm">
            <p>{t("Sign in to see your orders, saved products and address.")}</p>
            <button type="button" className="mt-2 font-semibold text-primary" onClick={() => onNavigate("auth")}>
              {t("Sign in")}
            </button>
          </Card>
        )}

        {/* Quick action tiles */}
        <div className="grid grid-cols-3 md:grid-cols-4 gap-2 mt-4">
          {[
            {
              l: t("Wishlist"),
              i: Heart,
              r: "wishlist",
              c: "bg-rose-100 dark:bg-rose-950 text-rose-600",
            },
            {
              l: t("Recent"),
              i: Clock,
              r: "recently-viewed",
              c: "bg-blue-100 dark:bg-blue-950 text-blue-600",
            },
            {
              l: t("Compare"),
              i: SlidersHorizontal,
              r: "compare",
              c: "bg-purple-100 dark:bg-purple-950 text-purple-600",
            },
            {
              l: "Reminders",
              i: Pill,
              r: "reminders",
              c: "bg-amber-100 dark:bg-amber-950 text-amber-600",
            },
          ].filter((q) => isScreenAvailable(q.r)).map((q) => {
            const I = q.i;
            return (
              <button
                key={q.l}
                onClick={() =>
                  q.r === "compare" ||
                  q.r === "recently-viewed" ||
                  q.r === "wishlist"
                    ? onNavigate(q.r)
                    : onNavigate("profile-sub", q.r)
                }
                className="p-3 rounded-xl border border-border hover:shadow-card transition flex flex-col items-center gap-1"
              >
                <div
                  className={`w-10 h-10 rounded-lg ${q.c} flex items-center justify-center`}
                >
                  <I className="w-4 h-4" />
                </div>
                <div className="text-xs font-semibold">{q.l}</div>
              </button>
            );
          })}
        </div>

        {groups
          .map((g) => ({ ...g, items: g.items.filter((it) => (it.page ? brandPath(it.page) !== null : it.route === "logout" || isScreenAvailable(it.route))) }))
          .filter((g) => g.items.length > 0)
          .map((g, gi) => (
          <div key={gi} className="mt-6">
            {g.t && (
              <h3 className="text-xs font-bold text-muted-foreground uppercase mb-2 px-1">
                {g.t}
              </h3>
            )}
            <Card className="divide-y divide-border overflow-hidden">
              {g.items.map((it, i) => {
                const I = it.icon;
                const handle = () => {
                  const page = it.page && brandPath(it.page);
                  if (page) return router.push(page);
                  if (it.route === "logout") {
                    logout();
                    onNavigate("home");
                    return;
                  }
                  if (["orders", "wishlist", "settings"].includes(it.route))
                    return onNavigate(it.route);
                  onNavigate("profile-sub", it.route);
                };
                return (
                  <button
                    key={i}
                    onClick={handle}
                    className={`w-full flex items-center gap-3 p-4 hover:bg-muted/50 transition text-left ${it.danger ? "text-red-700 dark:text-red-400" : ""}`}
                  >
                    <div
                      className={`w-9 h-9 rounded-lg ${it.danger ? "bg-destructive/10 text-destructive" : "bg-accent text-primary"} flex items-center justify-center`}
                    >
                      <I className="w-4 h-4" />
                    </div>
                    <div className="flex-1">
                      <div className="font-medium text-sm">{it.label}</div>
                      {it.sub && (
                        <div className="text-xs text-muted-foreground">
                          {it.sub}
                        </div>
                      )}
                    </div>
                    <ChevronRight className="w-4 h-4 text-muted-foreground" />
                  </button>
                );
              })}
            </Card>
          </div>
        ))}
      </div>
    </div>
  );
}
