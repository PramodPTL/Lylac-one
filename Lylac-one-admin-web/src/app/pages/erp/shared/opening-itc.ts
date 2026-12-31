import { TranslateService } from '@ngx-translate/core';

/** The server's code when stock with no purchase bill needs its input tax credit given (GST fix plan E1). */
export const ITC_NEEDED = 'ITC_NEEDED';

export interface OpeningItc {
  cgst: number;
  sgst: number;
  igst: number;
}

/**
 * Asks for the input tax credit taken on units of opening stock, by tax head, so it is never guessed.
 * Returns null when the user cancels or gives an amount that is not a number of 0 or more.
 */
export const askOpeningItc = (translate: TranslateService, what: string): OpeningItc | null => {
  const out: any = {};
  for (const head of ['cgst', 'sgst', 'igst']) {
    const typed = window.prompt(translate.instant('ERP.ITC.ASK', { head: head.toUpperCase(), what }), '0');
    if (typed === null) {
      return null;
    }
    const value = Number(typed.trim() === '' ? '0' : typed);
    if (!Number.isFinite(value) || value < 0) {
      return null;
    }
    // EPSILON so that 1.005 rounds up to 1.01, as a person would round it
    out[head] = Math.round((value + Number.EPSILON) * 100) / 100;
  }
  return out as OpeningItc;
};
