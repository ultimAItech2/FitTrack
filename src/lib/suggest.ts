// "What to do today": double progression. Stay at a weight until every set
// reaches the top of the target rep range, then add weight and start again at
// the bottom of the range.
import type { CompleteSet } from './analysis';
import type { Unit } from './types';
import { formatWeight, fromDisplay, toDisplay } from './units';

export interface RepTarget {
  min: number;
  max: number;
}

/** Reads "8", "8-12", "8–12" or "8 to 12 reps". Anything else (such as "AMRAP") has no target. */
export function parseTarget(text: string): RepTarget | null {
  const match = /^\s*(\d{1,3})\s*(?:(?:-|–|—|to)\s*(\d{1,3}))?\s*(?:reps?)?\s*$/i.exec(text);
  if (!match) return null;
  const a = Number(match[1]);
  const b = match[2] === undefined ? a : Number(match[2]);
  if (a <= 0 || b <= 0) return null;
  return { min: Math.min(a, b), max: Math.max(a, b) };
}

/** The smallest usual jump: 2.5 kg or 5 lb, and 1 kg or 2.5 lb for light weights. */
export function nextWeight(kg: number, unit: Unit): number {
  const shown = toDisplay(kg, unit);
  const step = unit === 'kg' ? (shown <= 10 ? 1 : 2.5) : shown <= 20 ? 2.5 : 5;
  return fromDisplay(Math.round((shown + step) * 100) / 100, unit);
}

export interface NextStep {
  /** raise: time to make it harder. hold: keep the weight and work on reps. */
  kind: 'raise' | 'hold';
  text: string;
  /** Weight in kilograms to load, when there is one to suggest. */
  weight?: number;
}

const reps = (n: number) => `${n} ${n === 1 ? 'rep' : 'reps'}`;

/**
 * A suggestion for today, from what was done last time and the exercise's
 * target. Returns null without a readable target or without earlier sets.
 */
export function nextStep(
  target: { targetSets: number; targetReps: string },
  previous: CompleteSet[],
  unit: Unit,
): NextStep | null {
  const range = parseTarget(target.targetReps);
  if (!range || previous.length === 0) return null;

  const first = previous[0].weight;
  const sameWeight = previous.every((s) => Math.abs(s.weight - first) < 0.01);
  const unweighted = previous.every((s) => s.weight === 0);
  const load = `${formatWeight(first, unit)} ${unit}`;
  const sets = target.targetSets;
  const allSets = previous.length >= sets;
  const count = previous.length === 1 ? 'Your set' : previous.length === 2 ? 'Both sets' : `All ${previous.length} sets`;

  if (previous.every((s) => s.reps >= range.max)) {
    if (!allSets) {
      return { kind: 'hold', text: `Do all ${sets} sets with ${reps(range.max)} before making it harder.` };
    }
    const reached = `${count} reached ${reps(range.max)}.`;
    if (unweighted) return { kind: 'raise', text: `${reached} Add weight or pick a harder variation.` };
    if (!sameWeight) return { kind: 'raise', text: `${reached} Add a little weight to each set.` };
    const weight = nextWeight(first, unit);
    return { kind: 'raise', text: `${reached} Add weight: try ${formatWeight(weight, unit)} ${unit}.`, weight };
  }

  const stay = unweighted ? 'Keep going' : sameWeight ? `Stay at ${load}` : 'Keep these weights';
  if (previous.some((s) => s.reps < range.min)) {
    return { kind: 'hold', text: `${stay} until every set reaches ${reps(range.min)}.` };
  }
  const goal = unweighted ? 'Make it harder' : 'Add weight';
  const more = unweighted ? 'Add a rep where you can' : `${stay} and add a rep where you can`;
  return { kind: 'hold', text: `${more}. ${goal} once every set reaches ${range.max}.` };
}
