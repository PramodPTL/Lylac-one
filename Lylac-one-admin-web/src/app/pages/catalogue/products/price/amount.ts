/** The plain number in a price the API has formatted for display, for example "₹1,234.00" or "Rs.99.50". */
export const amountOf = (formatted: string | null | undefined): string =>
  (formatted || '').replace(/^\D+/, '').replace(/,/g, '');

/**
 * The price to show in a field that saves the regular price. During a sale the API's `price` is the
 * sale price, which saving such a field would write over the regular price.
 */
export const regularPrice = (product: { price?: any; discounted?: boolean; originalPrice?: string }): any =>
  product.discounted && product.originalPrice ? amountOf(product.originalPrice) : product.price;
