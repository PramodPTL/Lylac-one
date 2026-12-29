import { Pipe, PipeTransform } from '@angular/core';

const RUPEES = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' });

/** An amount in Indian grouping, for example ₹1,23,456.00; nothing for no amount. */
export const inr = (value: number | string | null | undefined): string =>
  value === null || value === undefined || value === '' ? '' : RUPEES.format(Number(value) || 0);

@Pipe({ name: 'inr', standalone: false })
export class InrPipe implements PipeTransform {
  transform(value: number | string | null | undefined): string {
    return inr(value);
  }
}
