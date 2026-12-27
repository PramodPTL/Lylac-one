/** A unit of a product, and how many of its smallest unit it holds. */
export interface PackUnit {
  code: string;
  factor: number;
}

/** The pack a medicine is usually counted in: its strip, else its smallest pack. A syrup may have none. */
export const usualPack = (units: PackUnit[]): PackUnit | undefined => {
  const packs = units.filter(u => u.factor > 1).sort((a, b) => a.factor - b.factor);
  return packs.find(u => u.code.toUpperCase() === 'STRIP') || packs[0];
};
