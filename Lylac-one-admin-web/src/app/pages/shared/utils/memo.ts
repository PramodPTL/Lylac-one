/**
 * Keeps a value until one of its inputs changes (compared by identity), so that a getter bound in a
 * template returns the same object on every check instead of a new one.
 */
export class Memo {
  private readonly values = new Map<string, { inputs: unknown[]; value: unknown }>();

  get<T>(name: string, inputs: unknown[], make: () => T): T {
    const kept = this.values.get(name);
    if (kept && kept.inputs.length === inputs.length && kept.inputs.every((v, i) => v === inputs[i])) {
      return kept.value as T;
    }
    const value = make();
    this.values.set(name, { inputs, value });
    return value;
  }
}

/** The inputs that change a translated value: the language and its loaded texts. */
export const languageOf = (translate: { currentLang: string; translations?: Record<string, unknown> }): unknown[] =>
  [translate.currentLang, translate.translations?.[translate.currentLang]];
