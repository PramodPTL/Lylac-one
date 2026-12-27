import { environment } from '../../../../environments/environment';
import { screenLanguage, textLanguage } from './languages';

describe('languages', () => {
  const saved = (lang: string) => localStorage.setItem('lang', lang);

  afterEach(() => localStorage.removeItem('lang'));

  it('keeps the language chosen before', () => {
    saved('gu');
    expect(screenLanguage()).toBe('gu');
  });

  it('gives a language that is no longer offered up for the default one', () => {
    saved('fr');
    expect(screenLanguage()).toBe(environment.client.language.default);
    expect(textLanguage()).toBe('en');
  });

  it('reads the texts of a shop in English on a Hindi screen', () => {
    saved('hi');
    expect(textLanguage()).toBe('en');
  });

  describe('files', () => {
    const texts = (value: any, path = ''): [string, string][] => typeof value === 'string' ? [[path, value]]
      : Object.keys(value).reduce((all, key) => [...all, ...texts(value[key], `${path}.${key}`)], []);
    const read = async (lang: string) =>
      new Map(texts(await (await fetch(`/assets/i18n/${lang}.json`)).json()));
    const placeholders = (text: string) => (text.match(/{{.*?}}/g) || []).sort().join();

    environment.client.language.array.filter(lang => lang !== 'en').forEach(lang =>
      it(`has every English text in ${lang}, with the same placeholders`, async () => {
        const [english, translated] = [await read('en'), await read(lang)];
        expect(english.size).toBeGreaterThan(2000);
        expect([...translated.keys()].sort()).toEqual([...english.keys()].sort());
        expect([...english].filter(([key, text]) => placeholders(text) !== placeholders(translated.get(key) || '')))
          .toEqual([]);
      }));
  });
});
