import { describe, expect, it } from 'vitest';
import { nextStep, nextWeight, parseTarget } from './suggest';
import { fromDisplay } from './units';

const sets = (...pairs: [number, number][]) => pairs.map(([weight, reps]) => ({ weight, reps }));
const target = (targetReps: string, targetSets = 3) => ({ targetSets, targetReps });

describe('parseTarget', () => {
  it('reads single numbers and ranges', () => {
    expect(parseTarget('8')).toEqual({ min: 8, max: 8 });
    expect(parseTarget('8-12')).toEqual({ min: 8, max: 12 });
    expect(parseTarget(' 8 – 12 reps ')).toEqual({ min: 8, max: 12 });
    expect(parseTarget('6 to 8')).toEqual({ min: 6, max: 8 });
    expect(parseTarget('12-8')).toEqual({ min: 8, max: 12 });
  });

  it('gives up on anything else', () => {
    expect(parseTarget('')).toBeNull();
    expect(parseTarget('AMRAP')).toBeNull();
    expect(parseTarget('30s')).toBeNull();
    expect(parseTarget('0')).toBeNull();
  });
});

describe('nextWeight', () => {
  it('adds the smallest usual jump for the unit', () => {
    expect(nextWeight(60, 'kg')).toBe(62.5);
    expect(nextWeight(8, 'kg')).toBe(9);
    expect(nextWeight(fromDisplay(135, 'lb'), 'lb')).toBeCloseTo(fromDisplay(140, 'lb'), 6);
    expect(nextWeight(fromDisplay(15, 'lb'), 'lb')).toBeCloseTo(fromDisplay(17.5, 'lb'), 6);
  });
});

describe('nextStep', () => {
  it('says nothing without a target or without earlier sets', () => {
    expect(nextStep(target(''), sets([60, 12]), 'kg')).toBeNull();
    expect(nextStep(target('AMRAP'), sets([60, 12]), 'kg')).toBeNull();
    expect(nextStep(target('8-12'), [], 'kg')).toBeNull();
  });

  it('suggests more weight once every set is at the top of the range', () => {
    const step = nextStep(target('8-12'), sets([60, 12], [60, 12], [60, 13]), 'kg');
    expect(step).toEqual({ kind: 'raise', text: 'All 3 sets reached 12 reps. Add weight: try 62.5 kg.', weight: 62.5 });
  });

  it('suggests the weight in pounds when that is the unit', () => {
    const step = nextStep(target('5', 1), sets([fromDisplay(225, 'lb'), 5]), 'lb');
    expect(step?.text).toBe('Your set reached 5 reps. Add weight: try 230 lb.');
    expect(step?.weight).toBeCloseTo(fromDisplay(230, 'lb'), 6);
  });

  it('holds the weight while reps are inside the range', () => {
    const step = nextStep(target('8-12'), sets([60, 12], [60, 10], [60, 9]), 'kg');
    expect(step).toEqual({
      kind: 'hold',
      text: 'Stay at 60 kg and add a rep where you can. Add weight once every set reaches 12.',
    });
  });

  it('asks for the bottom of the range first', () => {
    const step = nextStep(target('8-12'), sets([60, 9], [60, 7], [60, 6]), 'kg');
    expect(step).toEqual({ kind: 'hold', text: 'Stay at 60 kg until every set reaches 8 reps.' });
  });

  it('wants all planned sets before raising', () => {
    const step = nextStep(target('8-12'), sets([60, 12], [60, 12]), 'kg');
    expect(step).toEqual({ kind: 'hold', text: 'Do all 3 sets with 12 reps before making it harder.' });
  });

  it('names no weight when the sets used different ones', () => {
    const top = nextStep(target('8'), sets([50, 8], [60, 8], [70, 8]), 'kg');
    expect(top).toEqual({ kind: 'raise', text: 'All 3 sets reached 8 reps. Add a little weight to each set.' });
    const low = nextStep(target('8'), sets([50, 8], [60, 8], [70, 5]), 'kg');
    expect(low).toEqual({ kind: 'hold', text: 'Keep these weights until every set reaches 8 reps.' });
  });

  it('handles sets without weight', () => {
    const top = nextStep(target('10-15', 2), sets([0, 15], [0, 15]), 'kg');
    expect(top).toEqual({ kind: 'raise', text: 'Both sets reached 15 reps. Add weight or pick a harder variation.' });
    const mid = nextStep(target('10-15', 2), sets([0, 14], [0, 11]), 'kg');
    expect(mid).toEqual({ kind: 'hold', text: 'Add a rep where you can. Make it harder once every set reaches 15.' });
    const low = nextStep(target('10-15', 2), sets([0, 9], [0, 7]), 'kg');
    expect(low).toEqual({ kind: 'hold', text: 'Keep going until every set reaches 10 reps.' });
  });
});
