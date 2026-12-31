// The help centre (brand site plan, module 4.3). Every article describes what the product does
// today, in short plain sentences. When a screen changes, change its article too. Texts marked with
// msg() also show on the home page, so their translations are in the main language files.

import { msg } from "@/i18n/translate";

export type HelpArticle = {
  slug: string;
  title: string;
  /** Read in order: a text, or a list of steps. */
  body: (string | { steps: string[] })[];
  /** Other words people search for. */
  words?: string;
  /** Shown first in the help centre. */
  popular?: boolean;
};

export type HelpTopic = { slug: string; name: string; summary: string; audience: "customer" | "pharmacy"; articles: HelpArticle[] };

export const HELP_TOPICS: HelpTopic[] = [
  {
    slug: "ordering",
    name: "Ordering",
    summary: "Find a pharmacy, order and follow your order.",
    audience: "customer",
    articles: [
      {
        slug: "place-an-order",
        title: "How do I order?",
        popular: true,
        words: "buy medicine checkout cart",
        body: [
          { steps: [
            "Choose a pharmacy near you, or open the link your pharmacy gave you.",
            "Search for a product and add it to your cart.",
            "Open the cart and go to checkout.",
            "Enter your address and choose delivery or pickup, where the pharmacy offers it.",
            "Choose how to pay and place the order.",
          ] },
          "You can order without an account. With an account you can follow the order and use your saved address.",
        ],
      },
      {
        slug: "find-a-pharmacy",
        title: "How do I find a pharmacy near me?",
        words: "nearby location area chemist shop",
        body: [
          "On the home page, choose your area or share your location. You then see the pharmacies within 10 km.",
          "If none is shown, no pharmacy near you has joined yet.",
        ],
      },
      {
        slug: "two-pharmacies",
        title: msg("Can I order from two pharmacies at once?"),
        words: "several shops one cart split",
        body: [
          msg("Yes. Your cart keeps the products of each pharmacy apart. At checkout, each pharmacy gets its own order, with its own delivery and payment."),
          msg("If one order cannot be placed, the other one still goes through. The products that were not ordered stay in your cart."),
        ],
      },
      {
        slug: "track-an-order",
        title: "Where is my order?",
        popular: true,
        words: "track status late delivery time",
        body: [
          "Sign in and open Orders. Each order shows its steps: placed, being prepared, out for delivery and delivered. A pickup order shows when it is ready to collect.",
          "For the time of delivery, call the pharmacy. Its phone number is on the order.",
          "If you ordered without an account, call the pharmacy and give your order number.",
        ],
      },
      {
        slug: "cancel-an-order",
        title: msg("How do I cancel an order?"),
        popular: true,
        words: "stop change mind",
        body: [
          msg("Open the order and choose Cancel order. You can do this until the pharmacy starts to prepare it."),
          msg("After that, call the pharmacy. Only the pharmacy can cancel the order then."),
        ],
      },
      {
        slug: "prescription-medicines",
        title: msg("Can I order prescription medicines?"),
        words: "rx doctor prescription upload",
        body: [
          msg("The product page says when a medicine needs a prescription. The pharmacy may ask you for it and may refuse the medicine without one."),
          msg("You cannot upload a prescription on Lylac-One yet. Show it to the pharmacy."),
        ],
      },
      {
        slug: "which-medicine",
        title: "Which medicine or dose should I take?",
        words: "advice doctor side effects emergency",
        body: [
          "We cannot answer that. Ask your doctor or pharmacist.",
          "In an emergency, call 112.",
        ],
      },
    ],
  },
  {
    slug: "delivery-and-pickup",
    name: "Delivery and pickup",
    summary: "Who delivers, what it costs and how to collect.",
    audience: "customer",
    articles: [
      {
        slug: "who-delivers",
        title: "Who delivers my order?",
        words: "courier rider",
        body: ["The pharmacy you ordered from. Lylac-One has no riders of its own. Call the pharmacy with questions about the delivery."],
      },
      {
        slug: "delivery-charge",
        title: msg("What does delivery cost?"),
        words: "fee free delivery pin code price",
        body: [
          msg("Each pharmacy sets its own charge. At checkout, enter your PIN code to see the charge for your address."),
          msg("Some pharmacies deliver free above an amount. The cart or checkout then says so."),
        ],
      },
      {
        slug: "pickup",
        title: "Can I collect the order myself?",
        words: "store pickup counter",
        body: ["Yes, if the pharmacy offers pickup. Choose it at checkout. Your order shows \"Ready for pickup\" when you can come."],
      },
    ],
  },
  {
    slug: "payment",
    name: "Payment",
    summary: "How to pay, and where to find your bill.",
    audience: "customer",
    articles: [
      {
        slug: "ways-to-pay",
        title: msg("How can I pay?"),
        popular: true,
        words: "cash card upi online cod",
        body: [
          msg("You pay the pharmacy: when the order reaches you, or at the counter when you collect it. Checkout shows what your pharmacy offers."),
          msg("You cannot pay online on Lylac-One. Nobody from Lylac-One will ask for your card number, UPI PIN or a one-time password."),
        ],
      },
      {
        slug: "get-an-invoice",
        title: "Where is my bill?",
        words: "tax invoice gst receipt download",
        body: [
          "Open the order. If the pharmacy issues bills online, you can download the tax invoice once the order is sent or handed over.",
          "If it does not, ask the pharmacy for a bill.",
        ],
      },
    ],
  },
  {
    slug: "returns",
    name: "Returns and problems",
    summary: "A wrong, damaged or missing product, and your money back.",
    audience: "customer",
    articles: [
      {
        slug: "wrong-or-damaged",
        title: "A product is wrong, damaged or missing",
        popular: true,
        words: "broken expired complaint exchange",
        body: [
          { steps: [
            "Call the pharmacy first. Its phone number is on your order.",
            "Keep the product, its packing and the bill.",
            "If the pharmacy does not solve it, open the order and choose Report a problem. We then look into it.",
          ] },
        ],
      },
      {
        slug: "get-money-back",
        title: "How do I get my money back?",
        words: "refund return",
        body: [
          "You paid the pharmacy, so the pharmacy pays you back. Ask it about its return rules before you open a medicine.",
          "If you do not agree with the answer, contact us.",
        ],
      },
    ],
  },
  {
    slug: "account",
    name: "Your account",
    summary: "Sign in, change your details and delete your account.",
    audience: "customer",
    articles: [
      {
        slug: "one-account",
        title: "Do I need an account for each pharmacy?",
        words: "register sign up",
        body: ["No. One Lylac-One account works at every pharmacy. A pharmacy sees only the orders you place with it."],
      },
      {
        slug: "forgot-password",
        title: "I forgot my password",
        popular: true,
        words: "reset login cannot sign in email",
        body: [
          { steps: ["Open the sign-in page and choose Forgot password.", "Enter your email address.", "Open the link in the email and choose a new password."] },
          "No email? Look in your spam folder, and check that you used the address you signed up with.",
        ],
      },
      {
        slug: "change-details",
        title: "How do I change my name, phone or address?",
        words: "edit profile address book",
        body: ["Sign in and open your profile. You can change your personal details in Settings, and keep several addresses. Orders already placed keep their address."],
      },
      {
        slug: "delete-account",
        title: "How do I delete my account?",
        words: "remove data privacy close",
        body: ["Sign in, open Settings and choose Delete Account. This cannot be undone. Records of past orders may have to be kept, because the law asks for them."],
      },
    ],
  },
  {
    slug: "joining",
    name: "Joining as a pharmacy",
    summary: "How to start, and what you need.",
    audience: "pharmacy",
    articles: [
      {
        slug: "how-to-join",
        title: "How does my pharmacy join?",
        words: "register store start demo open",
        body: [
          { steps: ["Request a demo and leave your phone number.", "We call you, and show you the store and the billing counter.", "We open your store, and you add your brand and products.", "You share your store link with your customers."] },
          "Only Lylac-One can open a store. You cannot open one yourself.",
        ],
      },
      {
        slug: "what-you-need",
        title: "What do I need to start?",
        words: "documents licence computer",
        body: [
          "A drug licence for the products you sell, your GST number if you have one, your address, phone number and opening hours.",
          "A computer or laptop with a browser and an internet connection. There is nothing to install.",
        ],
      },
      {
        slug: "bring-your-data",
        title: "Can I bring data from my old software?",
        words: "import csv migrate products stock",
        body: [
          "Yes. You can import products, opening stock with batches, customers, suppliers and opening balances from CSV files. Choose Open ERP, then Data import. There is a template for each kind of file.",
          "Each file is checked first. Nothing is saved while it has a mistake.",
        ],
      },
    ],
  },
  {
    slug: "running-your-store",
    name: "Running your store",
    summary: "Orders, delivery, products and staff.",
    audience: "pharmacy",
    articles: [
      {
        slug: "handle-orders",
        title: "How do I handle an online order?",
        popular: true,
        words: "accept prepare status deliver",
        body: [
          { steps: ["Open Orders. New orders are at the top.", "Accept the order. It moves to Preparing, and the customer can no longer cancel it.", "Choose Out for delivery or Ready for pickup.", "Choose Mark as delivered when the customer has it."] },
          "The customer sees each step.",
        ],
      },
      {
        slug: "set-delivery",
        title: "How do I set my delivery charge and area?",
        words: "pin code zone free delivery pickup",
        body: ["Open Settings, then Delivery. Turn home delivery and pickup on or off, and set the charge, the smallest order and the amount for free delivery. A PIN code can have its own charge."],
      },
      {
        slug: "change-look",
        title: "How do I change how my store looks?",
        words: "logo colour theme banner hours",
        body: ["Open Storefront. Add your logo, choose your colours, set your opening hours and arrange the parts of your home page. A preview shows the result before you save."],
      },
      {
        slug: "add-staff",
        title: "How do I give my staff access?",
        words: "user role permission employee",
        body: ["Open Settings, then Users and roles, and add a person with only the roles they need. For the billing counter and stock, choose Open ERP, then Employees and roles."],
      },
    ],
  },
];

export const helpTopic = (slug: string) => HELP_TOPICS.find((topic) => topic.slug === slug) ?? null;

export function helpArticle(topicSlug: string, slug: string): { topic: HelpTopic; article: HelpArticle } | null {
  const topic = helpTopic(topicSlug);
  const article = topic?.articles.find((entry) => entry.slug === slug);
  return topic && article ? { topic, article } : null;
}
