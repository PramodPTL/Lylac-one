// The text of /about and /trust. State only what is true today; company facts come from company.ts.

export const ABOUT = {
  title: "Your pharmacy knows you. We help it serve you online.",
  intro: "Lylac-One gives local pharmacies in India their own online store, under their own name.",
  sections: [
    {
      heading: "The problem",
      text: "On most shopping sites, people trust the site, not the seller. With medicine it is the other way round. People trust the pharmacist who knows their family and stocks the brand their doctor writes.",
    },
    {
      heading: "What we believe",
      text: "Trust belongs with the local pharmacy. So the pharmacy's name, logo and colours come first on its store, and ours stay in the background.",
    },
    {
      heading: "What we do",
      text: "We build the store, the order screen, the billing counter and the stock records. The pharmacy sells, delivers and looks after its customers.",
    },
    {
      heading: "Who runs it",
      text: "Lylac-One was founded by Pramod Patel.",
    },
  ],
};

export type TrustPoint = { heading: string; points: string[] };

export const TRUST_POINTS: TrustPoint[] = [
  {
    heading: "Who sells the medicine",
    points: [
      "The pharmacy sells it, not Lylac-One.",
      "Each store page shows the pharmacy's name, address and contact details.",
      "Stores are opened by Lylac-One. A pharmacy cannot put itself online without us.",
      "Lylac-One does not certify pharmacies. Ask the pharmacy for its drug licence number if you want to check it.",
    ],
  },
  {
    heading: "Prescription medicines",
    points: [
      "The pharmacy may ask for your prescription, and may refuse a medicine without one.",
      "Lylac-One does not check prescriptions and gives no medical advice.",
      "Narcotic medicines may not be sold through Lylac-One.",
    ],
  },
  {
    heading: "Your data",
    points: [
      "A pharmacy sees the orders you place with it, and not the ones you place elsewhere.",
      "Pharmacies do not see which other pharmacies you visited.",
      "You can delete your account in Settings.",
    ],
  },
  {
    heading: "Paying",
    points: [
      "You pay the pharmacy, on delivery or at the counter.",
      "Lylac-One does not ask for your card number, UPI PIN or a one-time password. Do not give them to anyone who says they are from Lylac-One.",
    ],
  },
];
