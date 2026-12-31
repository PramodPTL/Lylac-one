// Lylac-One's legal documents: drafts that describe what the product does today. Each one stays
// `reviewed: false` until a lawyer has checked it (src/config/publicContent.ts stops a public build
// until then). Relative imports only: next.config.ts reads this file.
import type { LegalDocument } from "./types";

const UPDATED = "2026-12-31";

export const LEGAL_DOCUMENTS: LegalDocument[] = [
  {
    slug: "privacy",
    title: "Privacy policy",
    summary: "What we keep about you, why we keep it, and who can see it.",
    reviewed: false,
    updated: UPDATED,
    sections: [
      {
        heading: "What we keep",
        list: [
          "Account: your name, email address, phone number and password. The password is stored in a scrambled form that cannot be read back.",
          "Addresses you save, and the address you give for an order.",
          "Orders: what you ordered, from which pharmacy, the amount and each step of the order.",
          "Lists you make while signed in, such as your wishlist and your carts.",
          "Pharmacies you visited while signed in, so that we can show them to you again.",
          "Demo requests from pharmacies: name, pharmacy, city, phone number and the best time to call.",
          "Questions and complaints you send us: your name, phone number, email address if you give one, and what you wrote. This can include health details, so only Lylac-One staff who answer can read them.",
        ],
      },
      {
        heading: "Who can see it",
        list: [
          "The pharmacy you order from sees that order, with your name, phone number and address, so that it can prepare and deliver it.",
          "Other pharmacies do not see that order.",
          "Pharmacies do not see your list of recently visited pharmacies.",
          "Lylac-One staff may look at your account or an order to answer a question or a complaint.",
        ],
      },
      {
        heading: "Your location",
        paragraphs: [
          "If you share your location or pick an area, we use it to find pharmacies near you. Your choice is kept on your own device. You can change it at any time.",
        ],
      },
      {
        heading: "Services from other companies",
        paragraphs: [
          "Our pages load their font from Google, and the home page shows a photo from Pexels. Those companies receive your internet address when the page loads.",
        ],
      },
      {
        heading: "Your choices",
        list: [
          "You can see and change your details in your account.",
          "You can choose whether we and each pharmacy may send you offers and news.",
          "You can delete your account in Settings. Records of past orders may have to be kept, because tax and medicine laws ask for them.",
        ],
      },
      { heading: "Questions about your data", paragraphs: ["Write to us, and we will answer."], facts: ["legalName", "address", "email"] },
    ],
  },
  {
    slug: "terms",
    title: "Terms of use",
    summary: "The rules for using Lylac-One, for customers and for pharmacies.",
    reviewed: false,
    updated: UPDATED,
    sections: [
      {
        heading: "What Lylac-One is",
        paragraphs: [
          "Lylac-One is a website where local pharmacies run their own online stores. Each pharmacy sells its own products, sets its own prices and is responsible for them. Lylac-One does not sell medicines.",
        ],
      },
      {
        heading: "When you order",
        list: [
          "Your order is placed with the pharmacy you chose. An order with products from two pharmacies becomes two orders.",
          "The pharmacy may accept or cancel an order, for example when a product is out of stock.",
          "You pay the pharmacy, in the way it offers at checkout.",
          "The pharmacy may ask for a prescription and may refuse a medicine without one.",
        ],
      },
      {
        heading: "Your account",
        list: [
          "Give correct details, and keep your password to yourself.",
          "Use the account only for yourself and the people you care for.",
          "Do not try to look at other people's data or disturb the service.",
        ],
      },
      {
        heading: "For pharmacies",
        list: [
          "Hold a valid drug licence for the products you sell, and follow the law on prescription medicines.",
          "Keep your prices, stock and store details correct.",
          "Use a customer's details only for that customer's order.",
        ],
      },
      {
        heading: "Not medical advice",
        paragraphs: [
          "Nothing on Lylac-One replaces a doctor or a pharmacist. Ask one of them which medicine or dose to take. In an emergency, call 112.",
        ],
      },
      { heading: "Contact", facts: ["legalName", "address", "email"] },
    ],
  },
  {
    slug: "refunds",
    title: "Cancellations and refunds",
    summary: "How to cancel an order, and what to do when something is wrong.",
    reviewed: false,
    updated: UPDATED,
    sections: [
      {
        heading: "Cancel an order",
        paragraphs: [
          "Open the order and choose to cancel it. The button shows while the order can still be cancelled. After that, call the pharmacy.",
        ],
      },
      {
        heading: "Wrong, damaged or missing items",
        paragraphs: [
          "Tell the pharmacy as soon as you can, and keep the item and its pack. The pharmacy sold you the item, so it decides on a return or a new one under its own terms and the law.",
        ],
      },
      {
        heading: "Refunds",
        paragraphs: [
          "You pay the pharmacy directly, so the pharmacy gives any refund. Lylac-One does not hold your money.",
        ],
      },
      {
        heading: "If you do not agree",
        paragraphs: ["Contact Lylac-One, and we will take it up with the pharmacy. You can also write to our grievance officer."],
        facts: ["email", "grievanceOfficer"],
      },
    ],
  },
  {
    slug: "delivery",
    title: "Delivery and pickup",
    summary: "Who delivers your order, what it costs and how to follow it.",
    reviewed: false,
    updated: UPDATED,
    sections: [
      {
        heading: "The pharmacy delivers",
        paragraphs: [
          "Each pharmacy delivers its own orders. It decides where it delivers, what it charges and whether you can collect the order yourself. You see the charge before you place the order.",
        ],
      },
      {
        heading: "When it arrives",
        paragraphs: ["Lylac-One does not promise a delivery time. Ask the pharmacy if you need a medicine by a certain time."],
      },
      {
        heading: "Follow your order",
        paragraphs: ["Your order shows each step the pharmacy records, such as accepted, on its way or ready for pickup."],
      },
      { heading: "In an emergency", paragraphs: ["Do not wait for a delivery. Go to the nearest hospital or call 112."] },
    ],
  },
  {
    slug: "prescriptions",
    title: "Prescription medicines",
    summary: "What to expect when a medicine needs a prescription.",
    reviewed: false,
    updated: UPDATED,
    sections: [
      {
        heading: "The pharmacy decides",
        paragraphs: [
          "Some medicines may be sold only with a doctor's prescription. The pharmacy may ask to see yours before it hands over the medicine, and it may refuse a medicine without one.",
          "Lylac-One does not check prescriptions.",
        ],
      },
      {
        heading: "How you know",
        paragraphs: [
          "A product page says when the pharmacy has marked the medicine as needing a prescription. If you are not sure, ask the pharmacy.",
        ],
      },
      {
        heading: "What pharmacies may not offer",
        paragraphs: [
          "A pharmacy may not use Lylac-One to sell medicines that the law does not allow it to sell this way, such as narcotic medicines.",
        ],
      },
    ],
  },
  {
    slug: "cookies",
    title: "Cookies and storage on your device",
    summary: "What the website keeps in your browser, why, and how to remove it.",
    reviewed: false,
    updated: UPDATED,
    sections: [
      {
        heading: "What we store",
        list: [
          "Your language, in a cookie, for one year.",
          "Your sign-in, so that you do not have to sign in on every page.",
          "Your cart, wishlist, products to compare, and what you saved for later or looked at.",
          "Recent searches, recently visited pharmacies and the area you picked.",
          "Light or dark colours.",
        ],
      },
      {
        heading: "What we do not store",
        paragraphs: ["We use no advertising cookies, and no cookies that follow you to other websites."],
      },
      {
        heading: "Remove it",
        paragraphs: ["Clear the data for this website in your browser. You are then signed out, and lists kept only on this device are gone."],
      },
    ],
  },
  {
    slug: "grievance",
    title: "Complaints and grievance officer",
    summary: "Who to write to when a problem is not solved.",
    reviewed: false,
    updated: UPDATED,
    sections: [
      {
        heading: "Start with the pharmacy",
        paragraphs: ["For a medicine, a delivery or a payment, the pharmacy can usually help fastest. Its phone number is on its store page."],
      },
      {
        heading: "Write to the grievance officer",
        paragraphs: [
          "If the problem is not solved, write to our grievance officer. Give your order number, if you have one, and say what went wrong.",
          "We confirm that we received a complaint within 48 hours, and aim to settle it within one month.",
          "You can also send it on the Contact page. You then get a ticket number, and can check the answer with it.",
        ],
        facts: ["grievanceOfficer", "legalName", "address", "phone", "email", "supportHours"],
      },
    ],
  },
];

export const legalDocument = (slug: string): LegalDocument | undefined =>
  LEGAL_DOCUMENTS.find((document) => document.slug === slug);

/** The documents a lawyer has not checked yet. */
export const unreviewedDocuments = (documents: LegalDocument[] = LEGAL_DOCUMENTS): LegalDocument[] =>
  documents.filter((document) => !document.reviewed);
