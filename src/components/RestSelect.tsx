import { formatClock } from '../lib/rest';
import { Icon } from './Icon';

const CHOICES = [30, 45, 60, 90, 120, 150, 180, 240, 300];

interface Props {
  /** Seconds, 0 for no timer, or null for "use the default". */
  value: number | null;
  onChange: (value: number | null) => void;
  label: string;
  /** When given, the list offers "Default" and shows this many seconds next to it. */
  defaultSeconds?: number;
}

/** A native picker for a rest time. The phone's own list is the easiest thing to use one-handed. */
export function RestSelect({ value, onChange, label, defaultSeconds }: Props) {
  const choices = value !== null && value > 0 && !CHOICES.includes(value) ? [...CHOICES, value].sort((a, b) => a - b) : CHOICES;
  return (
    <label className="field">
      <span>{label}</span>
      <span className="select">
        <select
          name="rest"
          value={value === null ? 'default' : String(value)}
          onChange={(e) => onChange(e.target.value === 'default' ? null : Number(e.target.value))}
        >
          {defaultSeconds !== undefined && (
            <option value="default">
              Default ({defaultSeconds > 0 ? formatClock(defaultSeconds) : 'no timer'})
            </option>
          )}
          <option value="0">No timer</option>
          {choices.map((s) => (
            <option key={s} value={s}>
              {formatClock(s)} min
            </option>
          ))}
        </select>
        <Icon name="down" size={18} />
      </span>
    </label>
  );
}
