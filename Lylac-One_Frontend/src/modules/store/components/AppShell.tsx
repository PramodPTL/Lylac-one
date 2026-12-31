"use client";

import { motion } from "framer-motion";
import { useOrderUpdates } from "@/modules/notifications/hooks/useOrderUpdates";
import {
  Search,
  MapPin,
  ShoppingCart,
  User,
  Home,
  Grid3x3,
  Package,
  Bell,
  Heart,
  Sun,
  Moon,
  LucideIcon,
} from "lucide-react";

import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { useSyncExternalStore } from "react";
import { isScreenAvailable } from "@/lib/previewScreens";
import type { ColourTheme } from "@/shared/hooks/usePersistedState";
import { useT } from "@/i18n/LanguageProvider";
import { LanguageSelect } from "@/i18n/LanguageSelect";

// ─────────────────────────────────────────────
// Types
// ─────────────────────────────────────────────

type View =
  | "home"
  | "location"
  | "search"
  | "categories"
  | "orders"
  | "cart"
  | "profile"
  | "profile-sub";

interface NavbarProps {
  location: string;
  cartCount: number;
  onNavigate: (view: View, subView?: string) => void;
  currentView: string;
  theme: ColourTheme;
  onToggleTheme: () => void;
  onLoginClick: () => void;
  isAuthed: boolean;
}

interface NavLinkProps {
  icon: LucideIcon;
  label: string;
  active: boolean;
  onClick: () => void;
}

interface BottomNavProps {
  currentView: string;
  onNavigate: (view: View) => void;
  cartCount: number;
}

// ─────────────────────────────────────────────
// Theme Icon Component
// ─────────────────────────────────────────────

function ThemeIcon({
  theme,
  mounted,
}: {
  theme: ColourTheme;
  mounted: boolean;
}) {
  if (!mounted) {
    return <div className="w-5 h-5" aria-hidden="true" />;
  }

  return theme === "dark" ? (
    <Sun className="w-5 h-5" />
  ) : (
    <Moon className="w-5 h-5" />
  );
}

// ─────────────────────────────────────────────
// Navbar
// ─────────────────────────────────────────────

/** No subscription: the value only changes once, from the server's answer to the browser's. */
const noChange = () => () => {};

export function Navbar({
  location,
  cartCount,
  onNavigate,
  currentView,
  theme,
  onToggleTheme,
  onLoginClick,
  isAuthed,
}: NavbarProps) {
  const t = useT();
  // Hooks MUST be inside the component
  // False on the server and while hydrating: the stored theme is known only in the browser.
  const mounted = useSyncExternalStore(noChange, () => true, () => false);

  return (
    <>
      {/* ───────────────── Desktop Navbar ───────────────── */}

      <header className="sticky top-0 z-40 hidden md:block bg-background/90 backdrop-blur-lg border-b border-border">
        <div className="container flex items-center gap-4 h-16">
          {/* Logo */}

          <button
            onClick={() => onNavigate("home")}
            className="flex items-center gap-2 shrink-0"
          >
            <div className="w-9 h-9 rounded-xl bg-linear-to-br from-primary to-secondary flex items-center justify-center shadow-soft">
              <Heart className="w-5 h-5 text-white" fill="white" />
            </div>

            <span className="text-xl font-bold text-primary tracking-tight">
              Lylac<span className="text-secondary">One</span>
            </span>
          </button>

          {/* Location */}

          <button
            onClick={() => onNavigate("location")}
            className="flex items-center gap-1.5 pl-4 pr-3 py-1.5 rounded-full hover:bg-muted transition text-sm"
          >
            <MapPin className="w-4 h-4 text-primary" />

            <span className="font-medium max-w-[180px] truncate">
              {location}
            </span>

            <span className="text-muted-foreground text-xs">▼</span>
          </button>

          {/* Search */}

          <div className="flex-1 max-w-2xl">
            <button
              onClick={() => onNavigate("search")}
              className="w-full flex items-center gap-2 h-10 px-4 rounded-full bg-muted/70 hover:bg-muted transition text-sm text-muted-foreground"
            >
              <Search className="w-4 h-4" />

              <span>{t("Search medicines, stores, health products…")}</span>
            </button>
          </div>

          {/* Navigation */}

          <nav className="flex items-center gap-1">
            <NavLink
              icon={Home}
              label={t("Home")}
              active={currentView === "home"}
              onClick={() => onNavigate("home")}
            />

            <NavLink
              icon={Grid3x3}
              label={t("Categories")}
              active={currentView === "categories"}
              onClick={() => onNavigate("categories")}
            />

            <NavLink
              icon={Package}
              label={t("Orders")}
              active={currentView === "orders"}
              onClick={() => onNavigate("orders")}
            />

            <LanguageSelect compact />

            {/* Desktop Theme Toggle */}

            <button
              onClick={onToggleTheme}
              className="p-2 rounded-full hover:bg-muted transition"
              aria-label={t("Toggle theme")}
            >
              <ThemeIcon theme={theme} mounted={mounted} />
            </button>

            {isScreenAvailable("notifications") && <OrderUpdatesBell onOpen={() => onNavigate("profile-sub", "notifications")} />}

            {/* Cart */}

            <button
              onClick={() => onNavigate("cart")}
              className="relative p-2 rounded-full hover:bg-muted transition"
              aria-label={cartCount > 0 ? t(cartCount === 1 ? "Cart, {cartCount} item" : "Cart, {cartCount} items", { cartCount }) : t("Cart")}
            >
              <ShoppingCart className="w-5 h-5" />

              {cartCount > 0 && (
                <Badge className="absolute -top-0.5 -right-0.5 h-5 w-5 flex items-center justify-center p-0 text-xs bg-secondary">
                  {cartCount}
                </Badge>
              )}
            </button>

            {/* Profile / Login */}

            {isAuthed ? (
              <button aria-label={t("Account")}
                onClick={() => onNavigate("profile")}
                className="p-2 rounded-full hover:bg-muted transition"
              >
                <User className="w-5 h-5" />
              </button>
            ) : (
              <Button
                size="sm"
                onClick={onLoginClick}
                className="rounded-full ml-1"
              >
                {t("Login")}
              </Button>
            )}
          </nav>
        </div>
      </header>

      {/* ───────────────── Mobile Top Bar ───────────────── */}

      <header className="sticky top-0 z-40 md:hidden bg-background/95 backdrop-blur-lg border-b border-border">
        <div className="px-4 py-3 flex items-center justify-between">
          {/* Mobile Location */}

          <button
            onClick={() => onNavigate("location")}
            className="flex items-center gap-1 text-left"
          >
            <MapPin className="w-4 h-4 text-primary shrink-0" />

            <div className="min-w-0">
              <div className="text-xs text-muted-foreground uppercase font-semibold">
                {t("Deliver to")}
              </div>

              <div className="text-sm font-semibold truncate max-w-[180px]">
                {location} ▼
              </div>
            </div>
          </button>

          {/* Mobile Actions */}

          <div className="flex items-center gap-1">
            <LanguageSelect compact />

            {/* Mobile Theme Toggle */}

            <button
              onClick={onToggleTheme}
              className="p-2 rounded-full hover:bg-muted"
              aria-label={t("Toggle theme")}
            >
              <ThemeIcon theme={theme} mounted={mounted} />
            </button>

            {/* Notifications */}

            {isScreenAvailable("notifications") && <OrderUpdatesBell onOpen={() => onNavigate("profile-sub", "notifications")} />}

            {/* Cart */}

            <button
              onClick={() => onNavigate("cart")}
              className="relative p-2 rounded-full hover:bg-muted"
              aria-label={t("Cart")}
            >
              <ShoppingCart className="w-5 h-5" />

              {cartCount > 0 && (
                <Badge className="absolute -top-0.5 -right-0.5 h-5 w-5 flex items-center justify-center p-0 text-xs bg-secondary">
                  {cartCount}
                </Badge>
              )}
            </button>
          </div>
        </div>

        {/* Mobile Search */}

        <div className="px-4 pb-3">
          <button
            onClick={() => onNavigate("search")}
            className="w-full flex items-center gap-2 h-10 px-4 rounded-full bg-muted/70 text-sm text-muted-foreground"
          >
            <Search className="w-4 h-4" />

            <span>{t("Search medicines, stores…")}</span>
          </button>
        </div>
      </header>
    </>
  );
}

// ─────────────────────────────────────────────
// NavLink
// ─────────────────────────────────────────────

function NavLink({ icon: Icon, label, active, onClick }: NavLinkProps) {
  return (
    <button
      onClick={onClick}
      className={`flex items-center gap-1.5 px-3 py-2 rounded-full text-sm font-medium transition ${
        active ? "bg-accent text-primary" : "text-foreground/70 hover:bg-muted"
      }`}
    >
      <Icon className="w-4 h-4" />

      {label}
    </button>
  );
}

// ─────────────────────────────────────────────
// Bottom Navigation
// ─────────────────────────────────────────────

export function BottomNav({
  currentView,
  onNavigate,
}: BottomNavProps) {
  const t = useT();
  const items: {
    id: View;
    icon: LucideIcon;
    label: string;
  }[] = [
    { id: "home", icon: Home, label: t("Home") },
    {
      id: "categories",
      icon: Grid3x3,
      label: t("Categories"),
    },
    { id: "search", icon: Search, label: t("Search") },
    { id: "orders", icon: Package, label: t("Orders") },
    { id: "profile", icon: User, label: t("Profile") },
  ];

  return (
    <nav className="md:hidden fixed bottom-0 inset-x-0 z-40 bg-background/95 backdrop-blur-xl border-t border-border">
      <div className="grid grid-cols-5 px-2 py-1.5">
        {items.map((it) => {
          const active = currentView === it.id;
          const Icon = it.icon;

          return (
            <button
              key={it.id}
              onClick={() => onNavigate(it.id)}
              className="relative flex flex-col items-center gap-0.5 py-1.5"
            >
              {active && (
                <motion.div
                  layoutId="bnav-active"
                  className="absolute -top-1.5 w-8 h-1 rounded-full bg-primary"
                />
              )}

              <Icon
                className={`w-5 h-5 ${
                  active ? "text-primary" : "text-muted-foreground"
                }`}
              />

              <span
                className={`text-xs font-medium ${
                  active ? "text-primary" : "text-muted-foreground"
                }`}
              >
                {it.label}
              </span>
            </button>
          );
        })}
      </div>
    </nav>
  );
}

// ─────────────────────────────────────────────
// Footer
// ─────────────────────────────────────────────

export function Footer() {
  const t = useT();
  return (
    <footer className="hidden md:block border-t border-border bg-muted/30 mt-16">
      <div className="container py-12 grid grid-cols-2 md:grid-cols-5 gap-8">
        {/* Brand */}

        <div className="col-span-2">
          <div className="flex items-center gap-2 mb-3">
            <div className="w-8 h-8 rounded-lg bg-linear-to-br from-primary to-secondary flex items-center justify-center">
              <Heart className="w-4 h-4 text-white" fill="white" />
            </div>

            <span className="text-lg font-bold text-primary">
              Lylac<span className="text-secondary">One</span>
            </span>
          </div>

          <p className="text-sm text-muted-foreground max-w-sm">
            {t("Order from your neighbourhood pharmacy online.")}
          </p>
        </div>

      </div>

      {/* Copyright */}

      <div className="border-t border-border py-4 text-center text-xs text-muted-foreground">
        {t("© 2026 Lylac One. All rights reserved.")}
      </div>
    </footer>
  );
}

/** The header bell (customer frontend 5.2): opens the order updates, with the number new on this device. */
function OrderUpdatesBell({ onOpen }: { onOpen: () => void }) {
  const t = useT();
  const { unseen } = useOrderUpdates();
  return (
    <button
      onClick={onOpen}
      className="relative p-2 rounded-full hover:bg-muted"
      aria-label={unseen > 0 ? t("Order updates, {unseen} new", { unseen }) : t("Order updates")}
    >
      <Bell className="w-5 h-5" />
      {unseen > 0 && (
        <span className="absolute -top-0.5 -right-0.5 min-w-4 h-4 rounded-full bg-destructive px-1 text-xs font-bold leading-4 text-white text-center" aria-hidden>
          {unseen > 9 ? "9+" : unseen}
        </span>
      )}
    </button>
  );
}
