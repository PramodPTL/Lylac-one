// Stories of real pharmacies on /stories (brand site plan, module 8.2). There are none yet, so the
// pages answer 404 and nothing links to them. Add a story only when the pharmacy itself told it and
// agreed to its text in writing: never an example, an invented number or a borrowed quote. With the
// first story in, take `unpublished` off `stories` in lib/brandPaths.ts and set `ready`.

export type Story = {
  slug: string;
  pharmacy: string;
  city: string;
  /** The pharmacy's own store page. */
  storeSlug?: string;
  /** One sentence for the list. */
  summary: string;
  /** What the pharmacy told, as it agreed to it. */
  paragraphs: string[];
  quote?: { text: string; person: string };
};

export const STORIES: Story[] = [];

export const story = (slug: string): Story | undefined => STORIES.find((entry) => entry.slug === slug);

export const storyHref = (slug: string) => `/stories/${slug}`;
