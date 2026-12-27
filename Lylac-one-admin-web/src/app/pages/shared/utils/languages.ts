import { environment } from '../../../../environments/environment';

const { array: screens, texts, default: standard } = environment.client.language;

/** The language the admin's screens open in: the one chosen before, if it is still offered. */
export const screenLanguage = (): string =>
  [localStorage.getItem('lang'), standard].find(lang => screens.includes(lang)) || 'en';

/**
 * The language to read and write the shops' own texts in, such as product names.
 * A Hindi screen still shows a shop whose texts are in English, so this is not always the screen's language.
 */
export const textLanguage = (): string => {
  const lang = screenLanguage();
  return texts.includes(lang) ? lang : texts[0];
};
