import { localDay, monthStart, returnPeriod } from './local-day';

describe('localDay', () => {
  it('gives the local calendar day, not the UTC one', () => {
    // 00:10 on 1 January local time is still 31 December in UTC east of Greenwich
    const justAfterMidnight = new Date(2027, 0, 1, 0, 10);
    expect(localDay(justAfterMidnight)).toBe('2027-01-01');
  });

  it('pads months and days', () => {
    expect(localDay(new Date(2026, 8, 5, 23, 59))).toBe('2026-09-05');
  });

  it('starts the month on its first day', () => {
    expect(monthStart(new Date(2026, 11, 30, 1, 0))).toBe('2026-12-01');
    expect(monthStart(new Date(2027, 0, 1, 0, 0))).toBe('2027-01-01');
  });
});

describe('returnPeriod', () => {
  it('gives the whole month', () => {
    expect(returnPeriod('2026-02', false)).toEqual({ from: '2026-02-01', to: '2026-02-28' });
  });

  it('gives the quarter the month falls in', () => {
    expect(returnPeriod('2026-11', true)).toEqual({ from: '2026-10-01', to: '2026-12-31' });
    expect(returnPeriod('2027-01', true)).toEqual({ from: '2027-01-01', to: '2027-03-31' });
  });
});
