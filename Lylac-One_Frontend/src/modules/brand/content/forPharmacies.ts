// The texts of /for-pharmacies (brand site plan, module 3.3). Everything here is what the product
// does today; the feature grid comes from features.ts, which shows only live features.
import type { Step } from "./howItWorks";

export const PROBLEMS: Step[] = [
  { title: "Customers search online", text: "People look for medicines on their phone. Without a page of your own, they find someone else's." },
  { title: "Stock and bills by hand", text: "Counting strips, checking expiry dates and writing bills takes time you could give to customers." },
  { title: "Orders spread everywhere", text: "Calls, messages and slips are easy to lose. One order screen shows what is new, packed and handed over." },
];

export const CONTROL: Step[] = [
  { title: "Your name first", text: "The store page carries your name, logo and colours. Customers order from you, not from us." },
  { title: "Your prices and stock", text: "You decide what you sell online and at what price." },
  { title: "Your delivery", text: "Set the areas you deliver to, your charge and the amount from which delivery is free. Or offer pickup only." },
  { title: "Your hours", text: "Set your opening hours. Customers see when you are open." },
];

export type Faq = { question: string; answer: string };

export const OWNER_FAQS: Faq[] = [
  { question: "What does it cost?", answer: "We have not published prices yet. Ask in the demo, and we will talk about what your pharmacy needs." },
  { question: "Who can see my sales and stock?", answer: "You and the staff you give access to. Other pharmacies cannot see them. Lylac-One can look at your store when it helps you or checks a problem." },
  { question: "I already use billing software. Can I move?", answer: "You can bring in products, opening stock with batches, customers and suppliers from CSV files. A trial run shows the mistakes before anything is saved. Or keep your software, and send its stock counts to your online store as a file." },
  { question: "Will you show my staff how to use it?", answer: "We go through the store, the order screen and the billing counter with you in the demo. Bring the people who will use them." },
  { question: "What if I want to stop?", answer: "Tell us, and we take your store page offline. Export your reports to Excel or PDF first, and keep the bills the law asks you to keep." },
  { question: "Do you deliver for me?", answer: "No. Your pharmacy delivers, or the customer collects the order from you." },
];
