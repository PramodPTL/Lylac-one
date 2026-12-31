import { BRAND_PAGES } from "./brandPaths";

/** The address of a help topic, or of one of its articles. */
export const helpHref = (topic: string, article?: string) => [BRAND_PAGES.help.path, topic, article].filter(Boolean).join("/");
