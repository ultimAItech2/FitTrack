import { useId } from 'react';
import { MAX_SETS } from '../lib/types';

/** The number of sets of an exercise, 1 to 12. */
export function SetsStepper({ value, onChange }: { value: number; onChange: (value: number) => void }) {
  const id = useId();
  return (
    <div className="field">
      <span id={id}>Sets</span>
      <div className="stepper" role="group" aria-labelledby={id}>
        <button type="button" onClick={() => onChange(Math.max(1, value - 1))} disabled={value <= 1} aria-label="One set fewer">
          −
        </button>
        <output aria-live="polite">{value}</output>
        <button type="button" onClick={() => onChange(Math.min(MAX_SETS, value + 1))} disabled={value >= MAX_SETS} aria-label="One set more">
          +
        </button>
      </div>
    </div>
  );
}
