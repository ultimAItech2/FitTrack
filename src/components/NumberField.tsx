import { useEffect, useState } from 'react';
import { parseNumber } from '../lib/units';

interface Props {
  value: number | null;
  onChange: (value: number | null) => void;
  label: string;
  placeholder?: string;
  /** Allow a decimal part (weights). Reps are whole numbers. */
  decimal?: boolean;
}

const show = (v: number | null) => (v == null ? '' : String(v));

/**
 * A number input that opens the numeric keypad on phones and accepts both
 * "82.5" and "82,5". It keeps its own text while focused so that half-typed
 * values such as "82." are not rewritten under the cursor.
 */
export function NumberField({ value, onChange, label, placeholder, decimal = false }: Props) {
  const [text, setText] = useState(show(value));
  const [focused, setFocused] = useState(false);

  useEffect(() => {
    if (!focused) setText(show(value));
  }, [value, focused]);

  const pattern = decimal ? /^\d{0,4}([.,]\d{0,2})?$/ : /^\d{0,3}$/;

  return (
    <input
      className="num"
      type="text"
      inputMode={decimal ? 'decimal' : 'numeric'}
      autoComplete="off"
      enterKeyHint="next"
      aria-label={label}
      placeholder={placeholder}
      value={text}
      onFocus={(e) => {
        setFocused(true);
        e.currentTarget.select();
      }}
      onBlur={() => setFocused(false)}
      onChange={(e) => {
        const next = e.currentTarget.value;
        if (!pattern.test(next)) return;
        setText(next);
        onChange(parseNumber(next));
      }}
    />
  );
}
