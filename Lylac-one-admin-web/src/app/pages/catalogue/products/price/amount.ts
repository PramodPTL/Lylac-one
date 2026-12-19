/** The plain number in a price the API has formatted for display, for example "₹1,234.00" or "Rs.99.50". */
export const amountOf = (formatted: string | null | undefined): string =>
  (formatted || '').replace(/^\D+/, '').replace(/,/g, '');
