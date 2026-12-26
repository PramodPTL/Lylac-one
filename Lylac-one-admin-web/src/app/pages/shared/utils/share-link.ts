/** Sharing a store's address. Only this browser remembers that it was done, for the setup list. */
const key = (code: string) => `ly.link-copied.${code}`;

export const wasShared = (code: string): boolean => localStorage.getItem(key(code)) === 'true';

export const markShared = (code: string) => localStorage.setItem(key(code), 'true');

/** Copies the address; false when the browser refuses. */
export const copyLink = async (code: string, url: string): Promise<boolean> => {
  try {
    await navigator.clipboard.writeText(url);
  } catch {
    return false;
  }
  markShared(code);
  return true;
};

/** Opens WhatsApp with a message to send; the person picks the chat. */
export const whatsappLink = (text: string): string => `https://wa.me/?text=${encodeURIComponent(text)}`;
