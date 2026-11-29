interface Props {
  /** Positions on the time axis and their values, oldest first. */
  points: { x: number; value: number }[];
}

const W = 84;
const H = 32;
const PAD = 5;

/** A small trend line: muted stroke, the latest value marked in the accent colour. */
export function Sparkline({ points }: Props) {
  if (points.length === 0) return null;
  const xs = points.map((p) => p.x);
  const vs = points.map((p) => p.value);
  const minX = Math.min(...xs);
  const maxX = Math.max(...xs);
  const lo = Math.min(...vs);
  const hi = Math.max(...vs);
  const px = (x: number) => (maxX === minX ? W - PAD : PAD + ((x - minX) / (maxX - minX)) * (W - 2 * PAD));
  const py = (v: number) => (hi === lo ? H / 2 : H - PAD - ((v - lo) / (hi - lo)) * (H - 2 * PAD));
  const d = points.map((p, i) => `${i === 0 ? 'M' : 'L'}${px(p.x).toFixed(1)},${py(p.value).toFixed(1)}`).join('');
  const end = points[points.length - 1];
  return (
    <svg className="spark" width={W} height={H} aria-hidden="true">
      {points.length > 1 && <path className="spark-line" d={d} />}
      <circle className="spark-dot" cx={px(end.x)} cy={py(end.value)} r={3.5} />
    </svg>
  );
}
