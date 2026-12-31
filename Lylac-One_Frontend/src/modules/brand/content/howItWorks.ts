// The steps on /how-it-works. Every line describes what the product does today.

export type Step = { title: string; text: string };

export const CUSTOMER_STEPS: Step[] = [
  { title: "Choose a pharmacy", text: "Pick your area to see the pharmacies within 10 km, or open the link your own pharmacy gave you." },
  { title: "Add your medicines", text: "Search the pharmacy's products and add them to your cart. You can shop at more than one pharmacy; each one gets its own order." },
  { title: "Check out", text: "Choose delivery or pickup, where the pharmacy offers it. You pay the pharmacy: on delivery or at the counter." },
  { title: "Follow your order", text: "The pharmacy updates the order as it is accepted, packed and handed over. You see each step in your orders." },
];

export const PHARMACY_STEPS: Step[] = [
  { title: "Talk to us", text: "Tell us about your pharmacy. We show you how the store and the billing counter work." },
  { title: "Set up your store", text: "Add your name, logo, colours, opening hours and delivery charges. The store page carries your brand." },
  { title: "Add your products", text: "Add products one by one or bring them in from a file, with prices and stock." },
  { title: "Go live", text: "Share your store link with your customers. Orders come to your order screen, and you decide how to deliver them." },
];
