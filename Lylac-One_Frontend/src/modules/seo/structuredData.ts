// Structured data for search engines (storefront plan R6, §16.2). Built only from what the page
// already shows: no rating unless reviews are switched on, and an article's reviewer only by name
// and qualification.

type Json = Record<string, unknown>;
type Fact = { value: string; sample: boolean };

export interface PharmacyInput {
  name: string;
  url: string;
  phone?: string | null;
  logo?: string | null;
  /** The store's address as one line, as its pages show it. */
  address?: string | null;
}

/** schema.org Pharmacy for a store's home page. */
export function pharmacyData(input: PharmacyInput): Json {
  const data: Json = { "@context": "https://schema.org", "@type": "Pharmacy", name: input.name, url: input.url };
  if (input.phone) data.telephone = input.phone;
  if (input.logo) data.image = input.logo;
  if (input.address?.trim()) data.address = { "@type": "PostalAddress", streetAddress: input.address.trim(), addressCountry: "IN" };
  return data;
}

/** schema.org Organization for Lylac-One itself. A company detail that is still a sample is left out. */
export function organizationData(url: string, facts: { legalName: Fact; address: Fact; email: Fact; phone: Fact }): Json {
  const data: Json = { "@context": "https://schema.org", "@type": "Organization", name: "Lylac-One", url };
  if (!facts.legalName.sample) data.legalName = facts.legalName.value;
  if (!facts.email.sample) data.email = facts.email.value;
  if (!facts.phone.sample) data.telephone = facts.phone.value;
  if (!facts.address.sample) data.address = { "@type": "PostalAddress", streetAddress: facts.address.value, addressCountry: "IN" };
  return data;
}

/** schema.org BreadcrumbList from names and absolute addresses, in order. */
export function breadcrumbData(items: { name: string; url: string }[]): Json {
  return {
    "@context": "https://schema.org",
    "@type": "BreadcrumbList",
    itemListElement: items.map((item, index) => ({ "@type": "ListItem", position: index + 1, name: item.name, item: item.url })),
  };
}

export interface ArticleInput {
  title: string;
  summary: string;
  url: string;
  author: string;
  reviewer?: { name: string; qualification: string } | null;
  publishedAt?: string | null;
  reviewedAt?: string | null;
  image?: string | null;
}

/**
 * schema.org MedicalWebPage for a health article: a kind of web page that carries who reviewed it
 * and when (reviewedBy, lastReviewed), which an Article cannot.
 */
export function articleData(input: ArticleInput): Json {
  const data: Json = {
    "@context": "https://schema.org",
    "@type": "MedicalWebPage",
    headline: input.title,
    description: input.summary,
    url: input.url,
    author: { "@type": "Organization", name: input.author },
    publisher: { "@type": "Organization", name: "Lylac-One" },
  };
  if (input.publishedAt) data.datePublished = input.publishedAt;
  if (input.reviewedAt) {
    data.lastReviewed = input.reviewedAt.slice(0, 10);
    data.dateModified = input.reviewedAt;
  }
  if (input.reviewer) data.reviewedBy = { "@type": "Person", name: input.reviewer.name, jobTitle: input.reviewer.qualification };
  if (input.image) data.image = input.image;
  return data;
}
