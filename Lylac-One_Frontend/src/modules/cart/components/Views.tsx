"use client";
import { useState } from "react";
import { isScreenAvailable, previewScreensOn } from "@/lib/previewScreens";
import { useQuery } from "@tanstack/react-query";
import { motion } from "framer-motion";
import {
  ArrowLeft,
  Trash2,
  Plus,
  Minus,
  Tag,
  ShieldCheck,
  Truck,
  Upload,
  MapPin,
  CreditCard,
  Check,
  Wallet,
  Package,
  Clock,
  ChevronRight,
  ShoppingCart,
  User,
  FileText,
  Bell,
  Heart,
  MapPinned,
  RefreshCw,
  HelpCircle,
  LogOut,
  Settings,
  Star,
  Percent,
  Users,
  FolderHeart,
  Pill,
  BookOpen,
  Gift,
  Info,
  Shield,
  Search as SearchIcon,
  SlidersHorizontal,
  Award,
  Sparkles,
} from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Card } from "@/components/ui/card";
import { Badge } from "@/components/ui/badge";
import { Separator } from "@/components/ui/separator";
import { RadioGroup, RadioGroupItem } from "@/components/ui/radio-group";
import { Label } from "@/components/ui/label";
import {
  Sheet,
  SheetContent,
  SheetHeader,
  SheetTitle,
  SheetTrigger,
} from "@/components/ui/sheet";
import { Checkbox } from "@/components/ui/checkbox";
import { Slider } from "@/components/ui/slider";
import {
  PHARMACIES,
  MEDICINES,
  CATEGORIES,
} from "@/lib/constants/mockData";
import { toast } from "sonner";
import { MedicineCard, CategoryCard } from "../../store/components/Cards";
import * as Icons from "lucide-react";
import { orderApi } from "@/services";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { formatMoney, orderDate, orderDetailView, orderStatusLabel } from "@/modules/order/lib/orderDetail";
import { PRESET_LOCATIONS, currentPosition } from "@/modules/marketplace/location";

export function OrdersView({ onBack, onOpenOrder }) {
  const ordersQuery = useQuery({
    queryKey: ["orders"],
    queryFn: () => orderApi.listOrders({ count: 25 }),
    retry: false,
  });
  const orders = ordersQuery.data?.orders || [];
  return (
    <div className="pb-24 md:pb-8">
      <div className="sticky top-0 z-30 bg-background/95 backdrop-blur-sm border-b border-border">
        <div className="container flex items-center gap-2 py-3">
          <button
            onClick={onBack}
            className="p-2 -ml-2 rounded-full hover:bg-muted md:hidden"
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
          <h1 className="text-lg font-bold">My Orders</h1>
        </div>
      </div>
      <div className="container py-4 space-y-3 max-w-3xl">
        {ordersQuery.isLoading && (
          <div className="py-12 text-center text-muted-foreground">
            Loading orders...
          </div>
        )}
        {ordersQuery.isError && (
          <div className="py-12 text-center text-muted-foreground">
            Sign in to view your orders.
          </div>
        )}
        {!ordersQuery.isLoading &&
          !ordersQuery.isError &&
          orders.length === 0 && (
            <div className="py-12 text-center text-muted-foreground">
              No orders yet.
            </div>
          )}
        {orders.map((o) => (
          <Card
            key={o.id}
            className="p-4 hover:shadow-card transition cursor-pointer"
            onClick={() => onOpenOrder(o.id, o.storeCode)}
          >
            <div className="flex items-center justify-between">
              <div>
                <div className="flex items-center gap-2">
                  <span className="font-bold text-sm">#{o.id}</span>
                  <Badge
                    className={
                      String(o.status).toUpperCase() === "DELIVERED"
                        ? "bg-success text-white"
                        : "bg-secondary text-white"
                    }
                  >
                    {orderStatusLabel(o.status)}
                  </Badge>
                </div>
                <div className="text-sm text-muted-foreground mt-0.5">
                  {o.pharmacy ? `${o.pharmacy} • ` : ""}{o.items} items
                </div>
                <div className="text-xs text-muted-foreground">{orderDate(o.date)}</div>
              </div>
              <div className="text-right">
                <div className="font-bold">{formatMoney(o.total, o.raw?.currency || "INR")}</div>
                <ChevronRight className="w-4 h-4 text-muted-foreground ml-auto mt-1" />
              </div>
            </div>
          </Card>
        ))}
      </div>
    </div>
  );
}

// =============== ORDER DETAIL ===============
// The real order from GET /api/v1/auth/orders/{id} (plan module 5.4). The map, delivery
// timeline and rider were made up, so they are gone until delivery tracking exists.
export function OrderTrackingView({ orderId, storeCode, onBack }) {
  const { isAuthed } = useAuth();
  const orderQuery = useQuery({
    queryKey: ["order", orderId, storeCode || null],
    queryFn: () => orderApi.getOrder(orderId, storeCode),
    enabled: Boolean(orderId) && isAuthed,
    retry: false,
  });
  const order = orderQuery.data?.raw ? orderDetailView(orderQuery.data.raw) : null;
  const status = (orderQuery.error as { response?: { status?: number } } | null)?.response?.status;
  let message = "";
  if (!orderId) message = "No order was chosen.";
  else if (!isAuthed) message = "Sign in to view this order.";
  else if (orderQuery.isLoading) message = "Loading your order...";
  else if (status === 404 || (orderQuery.isSuccess && !order)) message = "We couldn't find this order.";
  else if (status === 401) message = "Sign in to view this order.";
  else if (orderQuery.isError) message = "We couldn't load this order. Please try again.";
  return (
    <div className="pb-24 md:pb-8">
      <div className="sticky top-0 z-30 bg-background/95 backdrop-blur-sm border-b border-border">
        <div className="container flex items-center gap-2 py-3">
          <button
            onClick={onBack}
            className="p-2 -ml-2 rounded-full hover:bg-muted"
            aria-label="Back"
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
          <h1 className="text-lg font-bold">Order details</h1>
        </div>
      </div>
      {message || !order ? (
        <div className="container py-12 text-center text-muted-foreground">
          {message || "We couldn't find this order."}
        </div>
      ) : (
        <div className="container py-4 grid lg:grid-cols-3 gap-6 max-w-5xl">
          <div className="lg:col-span-2 space-y-4">
            <Card className="p-5">
              <div className="flex items-center justify-between gap-3">
                <div>
                  <div className="text-xs text-muted-foreground">Order</div>
                  <div className="font-bold">#{order.id}</div>
                  <div className="text-xs text-muted-foreground mt-0.5">
                    {[order.storeName, order.date].filter(Boolean).join(" • ")}
                  </div>
                </div>
                <Badge className="bg-secondary text-white">{order.status}</Badge>
              </div>
            </Card>
            <Card className="p-5">
              <h3 className="font-bold mb-3">Items</h3>
              <ul className="divide-y divide-border">
                {order.items.map((item) => (
                  <li key={item.key} className="flex items-center justify-between py-2 text-sm">
                    <div>
                      <div className="font-medium">{item.name}</div>
                      {item.sku && item.sku !== item.name && (
                        <div className="text-xs text-muted-foreground">{item.sku}</div>
                      )}
                    </div>
                    <div className="text-muted-foreground">Qty {item.quantity}</div>
                  </li>
                ))}
              </ul>
            </Card>
            {order.comments && (
              <Card className="p-5">
                <h3 className="font-bold mb-2">Your note</h3>
                <p className="text-sm text-muted-foreground">{order.comments}</p>
              </Card>
            )}
          </div>
          <div className="space-y-4">
            <Card className="p-5">
              <h3 className="font-bold mb-3">Bill</h3>
              <div className="space-y-1.5 text-sm">
                {order.totals.map((line) => (
                  <div
                    key={line.code}
                    className={`flex justify-between ${line.grand ? "font-bold pt-2 border-t border-border" : ""}`}
                  >
                    <span>{line.label}</span>
                    <span>{line.amount}</span>
                  </div>
                ))}
              </div>
              {order.payment && (
                <div className="text-xs text-muted-foreground mt-3">
                  Payment: {order.payment}
                </div>
              )}
            </Card>
            {order.delivery.length > 0 && (
              <Card className="p-5">
                <h3 className="font-bold mb-2">Delivery address</h3>
                <div className="text-sm text-muted-foreground space-y-0.5">
                  {order.delivery.map((line, i) => (
                    <div key={i}>{line}</div>
                  ))}
                </div>
              </Card>
            )}
          </div>
        </div>
      )}
    </div>
  );
}

// =============== PROFILE ===============
type ProfileItem = {
  icon: React.ComponentType<{ className?: string }>;
  label: string;
  sub?: string;
  route: string;
  danger?: boolean;
};

export function ProfileView({ onBack, onNavigate }) {
  const { profile, isAuthed, logout } = useAuth();
  const profileName =
    [profile?.firstName, profile?.lastName].filter(Boolean).join(" ") ||
    "Your profile";
  const profileEmail =
    profile?.emailAddress || "Sign in to manage your account";
  const groups: { t: string; items: ProfileItem[] }[] = [
    {
      t: "Orders & Prescriptions",
      items: [
        {
          icon: Package,
          label: "My Orders",
          sub: "Your orders and their status",
          route: "orders",
        },
        {
          icon: Heart,
          label: "Wishlist",
          sub: "Saved medicines",
          route: "wishlist",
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
      t: "Account",
      items: [
        {
          icon: User,
          label: "Edit Profile",
          sub: "Name, email, phone",
          route: "settings",
        },
        {
          icon: MapPinned,
          label: "Saved Addresses",
          sub: "Delivery addresses",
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
          label: "Notifications",
          sub: "Updates",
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
      t: "Support & More",
      items: [
        {
          icon: HelpCircle,
          label: "Help Center",
          sub: "FAQs & guides",
          route: "help",
        },
        {
          icon: Info,
          label: "Contact Support",
          sub: "Get in touch",
          route: "contact",
        },
        { icon: Shield, label: "Privacy Policy", route: "privacy-policy" },
        { icon: BookOpen, label: "Terms & Conditions", route: "terms" },
        {
          icon: Sparkles,
          label: "About Lylac One",
          sub: "v1.0.0",
          route: "about",
        },
        {
          icon: Settings,
          label: "Settings",
          sub: "Preferences",
          route: "settings",
        },
      ],
    },
    {
      t: "",
      items: [{ icon: LogOut, label: "Logout", danger: true, route: "logout" }],
    },
  ];

  return (
    <div className="pb-24 md:pb-8">
      <div className="sticky top-0 z-30 bg-background/95 backdrop-blur-sm border-b border-border">
        <div className="container flex items-center gap-2 py-3">
          <button
            onClick={onBack}
            className="p-2 -ml-2 rounded-full hover:bg-muted md:hidden"
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
          <h1 className="text-lg font-bold">Profile</h1>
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
                Edit profile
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

        {/* Quick action tiles */}
        <div className="grid grid-cols-3 md:grid-cols-4 gap-2 mt-4">
          {[
            {
              l: "Wishlist",
              i: Heart,
              r: "wishlist",
              c: "bg-rose-100 dark:bg-rose-950 text-rose-600",
            },
            {
              l: "Recent",
              i: Clock,
              r: "recently-viewed",
              c: "bg-blue-100 dark:bg-blue-950 text-blue-600",
            },
            {
              l: "Compare",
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
          .map((g) => ({ ...g, items: g.items.filter((it) => it.route === "logout" || isScreenAvailable(it.route)) }))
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
                    className={`w-full flex items-center gap-3 p-4 hover:bg-muted/50 transition text-left ${it.danger ? "text-destructive" : ""}`}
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

// =============== CATEGORIES ===============
export function CategoriesView({ onBack, onNavigate }) {
  return (
    <div className="pb-24 md:pb-8">
      <div className="sticky top-0 z-30 bg-background/95 backdrop-blur-sm border-b border-border">
        <div className="container flex items-center gap-2 py-3">
          <button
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

// =============== LOCATION ===============
// Picks the location used for nearby pharmacies (plan module 2.8): the device position,
// or one of the preset areas. currentLocation and the value passed to onSelect are
// PickedLocation objects with latitude and longitude.
export function LocationView({ onBack, currentLocation, onSelect }) {
  const [locating, setLocating] = useState(false);
  const useDevicePosition = async () => {
    setLocating(true);
    try {
      onSelect(await currentPosition());
      toast.success("Showing pharmacies near you");
    } catch (error) {
      toast.error(error instanceof Error ? error.message : "Your location could not be found.");
    } finally {
      setLocating(false);
    }
  };
  return (
    <div className="pb-24 md:pb-8">
      <div className="sticky top-0 z-30 bg-background/95 backdrop-blur-sm border-b border-border">
        <div className="container flex items-center gap-2 py-3">
          <button
            onClick={onBack}
            className="p-2 -ml-2 rounded-full hover:bg-muted"
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
          <h1 className="text-lg font-bold">Select Location</h1>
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
              <div className="font-semibold">Use current location</div>
              <div className="text-xs text-muted-foreground">
                {locating ? "Finding your location…" : "Your browser asks before sharing it"}
              </div>
            </div>
            <ChevronRight className="w-4 h-4 text-muted-foreground" />
          </button>
        </Card>
        <div className="mt-6">
          <h3 className="text-xs font-bold text-muted-foreground uppercase mb-2">
            Popular Locations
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

// =============== STORE CATALOG (Amazon/Blinkit seller-style) ===============
export function StoreView({
  storeId,
  onBack,
  onOpenMedicine,
  cart,
  onAddToCart,
  onNavigate,
  wishlist,
  toggleWishlist,
}) {
  const store = PHARMACIES.find((p) => p.id === storeId) || PHARMACIES[0];
  const [q, setQ] = useState("");
  const [activeCat, setActiveCat] = useState("all");
  const [saved, setSaved] = useState(false);
  const [showFilters, setShowFilters] = useState(false);
  const [filters, setFilters] = useState({
    inStock: true,
    rx: false,
    priceRange: [0, 500],
    discount: 0,
    sort: "popular",
  });

  const meds = MEDICINES.filter((m) => {
    if (q && !`${m.name} ${m.brand}`.toLowerCase().includes(q.toLowerCase()))
      return false;
    if (activeCat !== "all" && m.category !== activeCat) return false;
    if (filters.rx && !m.rx) return false;
    if (filters.inStock && !m.inStock) return false;
    if (m.price < filters.priceRange[0] || m.price > filters.priceRange[1])
      return false;
    if (m.discount < filters.discount) return false;
    return true;
  }).sort((a, b) => {
    if (filters.sort === "low") return a.price - b.price;
    if (filters.sort === "high") return b.price - a.price;
    if (filters.sort === "discount") return b.discount - a.discount;
    if (filters.sort === "rating") return b.rating - a.rating;
    return b.reviews - a.reviews;
  });

  // categories present in this store (mock: use all)
  const storeCats = [
    { id: "all", name: "All", color: "bg-primary text-primary-foreground" },
    ...CATEGORIES.slice(0, 8),
  ];

  return (
    <div className="pb-24 md:pb-8">
      {/* Store banner */}
      <div className="relative h-44 md:h-52">
        <img
          src={store.image}
          className="w-full h-full object-cover"
          alt={store.name}
        />
        <div className="absolute inset-0 bg-linear-to-t from-black/85 via-black/40 to-black/40" />
        <button
          onClick={onBack}
          className="absolute top-4 left-4 p-2 rounded-full bg-white/95 shadow-lg"
        >
          <ArrowLeft className="w-5 h-5" />
        </button>
        <button
          onClick={() => {
            setSaved(!saved);
            toast.success(saved ? "Removed from saved" : "Pharmacy saved!");
          }}
          className="absolute top-4 right-4 p-2 rounded-full bg-white/95 shadow-lg"
        >
          <Heart
            className={`w-5 h-5 ${saved ? "fill-rose-500 text-rose-500" : ""}`}
          />
        </button>
        <div className="absolute bottom-3 inset-x-0 container text-white">
          <div className="flex items-end gap-3">
            <div className="w-14 h-14 rounded-2xl bg-white text-primary text-2xl font-bold flex items-center justify-center shadow-xl">
              {store.logo}
            </div>
            <div className="flex-1 min-w-0">
              <h1 className="text-xl md:text-2xl font-bold truncate">
                {store.name}
              </h1>
              <div className="text-xs opacity-90 truncate">
                {store.address} • {store.hours}
              </div>
              <div className="flex items-center flex-wrap gap-2 mt-1 text-[11px]">
                <span className="flex items-center gap-1 bg-success px-2 py-0.5 rounded-full font-bold">
                  <Star className="w-3 h-3 fill-current" />
                  {store.rating}
                </span>
                <span className="flex items-center gap-1">
                  <Truck className="w-3 h-3" />
                  {store.deliveryTime}
                </span>
                <span className="flex items-center gap-1">
                  <MapPin className="w-3 h-3" />
                  {store.distance}
                </span>
                <span
                  className={`px-2 py-0.5 rounded-full font-semibold ${store.isOpen ? "bg-success/90" : "bg-destructive/90"}`}
                >
                  {store.isOpen ? "Open" : "Closed"}
                </span>
              </div>
            </div>
          </div>
        </div>
      </div>

      {/* Store info bar */}
      <div className="container mt-3 grid grid-cols-2 sm:grid-cols-4 gap-2">
        {[
          { l: "Delivery", v: store.deliveryTime, i: Clock },
          { l: "Free above", v: `₹${store.minOrder}`, i: Truck },
          { l: "Distance", v: store.distance, i: MapPin },
          { l: "Reviews", v: `${store.reviews}+`, i: Star },
        ].map((s) => {
          const I = s.i;
          return (
            <div
              key={s.l}
              className="p-3 rounded-xl bg-muted/50 flex items-center gap-2 text-xs"
            >
              <I className="w-4 h-4 text-primary shrink-0" />
              <div>
                <div className="text-muted-foreground">{s.l}</div>
                <div className="font-bold">{s.v}</div>
              </div>
            </div>
          );
        })}
      </div>

      {/* Sticky search + categories */}
      <div className="sticky top-16 md:top-16 z-20 bg-background/95 backdrop-blur-sm border-b border-border mt-4">
        <div className="container py-3">
          <div className="flex gap-2">
            <div className="flex-1 relative">
              <SearchIcon className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-muted-foreground" />
              <input
                value={q}
                onChange={(e) => setQ(e.target.value)}
                placeholder={`Search in ${store.name}…`}
                className="w-full h-11 pl-10 rounded-full bg-muted/70 border-none outline-hidden focus:ring-2 focus:ring-primary"
              />
            </div>
            <Sheet open={showFilters} onOpenChange={setShowFilters}>
              <SheetTrigger asChild>
                <Button
                  variant="outline"
                  size="icon"
                  className="rounded-full shrink-0"
                >
                  <SlidersHorizontal className="w-4 h-4" />
                </Button>
              </SheetTrigger>
              <SheetContent
                side="right"
                className="w-full sm:max-w-md overflow-y-auto"
              >
                <SheetHeader>
                  <SheetTitle>Filters & Sort</SheetTitle>
                </SheetHeader>
                <div className="mt-6 space-y-6">
                  <div>
                    <h4 className="font-semibold mb-3">Sort by</h4>
                    <RadioGroup
                      value={filters.sort}
                      onValueChange={(v) => setFilters({ ...filters, sort: v })}
                      className="space-y-2"
                    >
                      {[
                        { v: "popular", l: "Popularity" },
                        { v: "low", l: "Price: Low to High" },
                        { v: "high", l: "Price: High to Low" },
                        { v: "discount", l: "Discount" },
                        { v: "rating", l: "Customer Rating" },
                      ].map((s) => (
                        <label
                          key={s.v}
                          className="flex items-center gap-2 text-sm"
                        >
                          <RadioGroupItem value={s.v} />
                          {s.l}
                        </label>
                      ))}
                    </RadioGroup>
                  </div>
                  <div>
                    <h4 className="font-semibold mb-3">Price Range</h4>
                    <Slider
                      value={filters.priceRange}
                      onValueChange={(v) =>
                        setFilters({ ...filters, priceRange: v })
                      }
                      min={0}
                      max={500}
                      step={10}
                    />
                    <div className="flex justify-between mt-2 text-sm text-muted-foreground">
                      <span>₹{filters.priceRange[0]}</span>
                      <span>₹{filters.priceRange[1]}</span>
                    </div>
                  </div>
                  <div className="space-y-3">
                    <h4 className="font-semibold">Availability</h4>
                    <label className="flex items-center gap-2 text-sm">
                      <Checkbox
                        checked={filters.inStock}
                        onCheckedChange={(c) =>
                          setFilters({ ...filters, inStock: c === true })
                        }
                      />{" "}
                      In Stock only
                    </label>
                    <label className="flex items-center gap-2 text-sm">
                      <Checkbox
                        checked={filters.rx}
                        onCheckedChange={(c) =>
                          setFilters({ ...filters, rx: c === true })
                        }
                      />{" "}
                      Prescription Required
                    </label>
                  </div>
                  <div>
                    <h4 className="font-semibold mb-3">Discount</h4>
                    <div className="grid grid-cols-4 gap-2">
                      {[0, 10, 20, 30].map((d) => (
                        <button
                          key={d}
                          onClick={() =>
                            setFilters({ ...filters, discount: d })
                          }
                          className={`px-3 py-2 rounded-lg text-xs font-medium border ${filters.discount === d ? "bg-primary text-primary-foreground border-primary" : "border-border hover:bg-muted"}`}
                        >
                          {d === 0 ? "Any" : `${d}%+`}
                        </button>
                      ))}
                    </div>
                  </div>
                  <Button
                    onClick={() => setShowFilters(false)}
                    className="w-full rounded-full"
                  >
                    Apply
                  </Button>
                </div>
              </SheetContent>
            </Sheet>
          </div>
        </div>
        <div className="container pb-3">
          <div className="flex gap-2 overflow-x-auto no-scrollbar">
            {storeCats.map((c) => {
              const iconName = "icon" in c ? c.icon : undefined;
              const Icon = iconName ? Icons[iconName] || null : null;
              const active = activeCat === c.id;
              return (
                <button
                  key={c.id}
                  onClick={() => setActiveCat(c.id)}
                  className={`shrink-0 flex items-center gap-1.5 px-3 py-1.5 rounded-full text-xs font-semibold transition ${active ? "bg-primary text-primary-foreground" : "bg-muted text-foreground hover:bg-accent"}`}
                >
                  {Icon && <Icon className="w-3.5 h-3.5" />}
                  {c.name}
                </button>
              );
            })}
          </div>
        </div>
      </div>

      <div className="container py-4">
        <div className="text-sm text-muted-foreground mb-3">
          {meds.length} products{" "}
          {q && (
            <>
              for "<span className="font-semibold text-foreground">{q}</span>"
            </>
          )}
        </div>
        {meds.length === 0 ? (
          <div className="text-center py-16 text-muted-foreground">
            <SearchIcon className="w-12 h-12 mx-auto opacity-30 mb-3" />
            <p>No products match your filters.</p>
          </div>
        ) : (
          <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 gap-3">
            {meds.map((m) => (
              <MedicineCard
                key={m.id}
                medicine={m}
                onClick={() => onOpenMedicine(m.id)}
                onAdd={() => onAddToCart(m, 1)}
                onInc={() => onAddToCart(m, 1)}
                onDec={() => onAddToCart(m, -1)}
                cartQty={cart.find((c) => c.id === m.id)?.qty || 0}
                wishlisted={wishlist?.includes(m.id)}
                onToggleWish={() => toggleWishlist?.(m.id)}
              />
            ))}
          </div>
        )}
      </div>
    </div>
  );
}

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
          <button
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
