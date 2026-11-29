import { describe, expect, it } from 'vitest';
import { niceTicks } from './chart';

describe('niceTicks', () => {
  it('picks round steps that cover the range', () => {
    expect(niceTicks(0, 9300, 3)).toEqual([0, 5000, 10000]);
    expect(niceTicks(0, 12400, 3)).toEqual([0, 5000, 10000, 15000]);
    expect(niceTicks(96, 107, 3)).toEqual([95, 100, 105, 110]);
    expect(niceTicks(8, 12, 3)).toEqual([8, 10, 12]);
  });

  it('copes with a flat or empty range', () => {
    expect(niceTicks(100, 100, 3)).toEqual([95, 100, 105]);
    const flat = niceTicks(0, 0, 3);
    expect(flat[0]).toBeLessThan(0);
    expect(flat.at(-1)).toBeGreaterThan(0);
  });
});
