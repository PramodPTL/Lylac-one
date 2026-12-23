/** An API value that should be a list. Anything else reads as an empty list, so the screen shows its empty state. */
export const asList = <T = any>(value: unknown): T[] => Array.isArray(value) ? value : [];
