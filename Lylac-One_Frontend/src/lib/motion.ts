// Smooth scrolling only for visitors who have not asked their device for reduced motion
// (plan module 7.4). CSS cannot change a scroll started from script, so callers ask here.
export function scrollBehavior(): ScrollBehavior {
  if (typeof window === "undefined" || typeof window.matchMedia !== "function") return "auto";
  return window.matchMedia("(prefers-reduced-motion: reduce)").matches ? "auto" : "smooth";
}
