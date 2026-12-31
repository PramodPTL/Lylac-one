// The texts of Lylac-One's own sections on the home page (brand site plan, module 5.1). State only
// what the product does today; the questions come from the help centre.
import { msg } from "@/i18n/translate";
import { helpArticle } from "./help/articles";
import type { Step } from "./howItWorks";

export const HOME_STEPS: Step[] = [
  { title: msg("Choose a pharmacy"), text: msg("Pick your area to see the pharmacies near you, or open the link your pharmacy gave you.") },
  { title: msg("Add your medicines"), text: msg("Search the pharmacy's products and add them to your cart.") },
  { title: msg("Get it delivered, or collect it"), text: msg("The pharmacy tells you which of the two it offers. You pay the pharmacy.") },
];

export const HOME_REASONS: Step[] = [
  { title: msg("A pharmacist you know"), text: msg("You order from a shop near you, and can call it when you have a question.") },
  { title: msg("One account"), text: msg("One Lylac-One account works at every pharmacy here.") },
  { title: msg("Several shops, one cart"), text: msg("Order from more than one pharmacy at once. Each one gets its own order.") },
];

export const OWNER_BENEFITS: string[] = [
  msg("Your name, logo and colours on the store page"),
  msg("Online orders and the billing counter in one system"),
  msg("Stock with batches and expiry dates"),
];

export const HOME_SAFETY: string[] = [
  msg("The pharmacy sells the medicine, not Lylac-One."),
  msg("Only Lylac-One can open a store here. We do not certify pharmacies."),
  msg("Narcotic medicines may not be sold through Lylac-One."),
  msg("You pay the pharmacy. We never ask for a card number, UPI PIN or one-time password."),
];

const HOME_QUESTIONS: [string, string][] = [
  ["ordering", "two-pharmacies"],
  ["delivery-and-pickup", "delivery-charge"],
  ["payment", "ways-to-pay"],
  ["ordering", "cancel-an-order"],
  ["ordering", "prescription-medicines"],
];

/** Five questions with the answers of the help centre, so the two never differ. */
export const homeQuestions = () =>
  HOME_QUESTIONS.flatMap(([topic, slug]) => {
    const found = helpArticle(topic, slug)?.article;
    return found ? [{ question: found.title, answer: found.body.filter((part) => typeof part === "string").join(" ") }] : [];
  });
