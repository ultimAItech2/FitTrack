import { niceTicks, useScrub, useWidth } from './chart';

export interface Point {
  /** Position on the time axis (running week number). */
  x: number;
  caption: string;
  value: number;
}

interface Props {
  points: Point[];
  format: (value: number) => string;
  formatTick: (value: number) => string;
  /** Label for a position on the time axis. */
  xLabel: (x: number) => string;
  valueLabel: string;
  ariaLabel: string;
  /** Heading of the first column in the table view. */
  xHeading?: string;
}

const HEIGHT = 190;
const M = { top: 10, right: 12, bottom: 24, left: 42 };

export function LineChart({ points, format, formatTick, xLabel, valueLabel, ariaLabel, xHeading = 'Week' }: Props) {
  const [wrapRef, width] = useWidth<HTMLDivElement>();
  const plotW = Math.max(0, width - M.left - M.right);
  const plotH = HEIGHT - M.top - M.bottom;

  const xs = points.map((p) => p.x);
  const minX = Math.min(...xs);
  const maxX = Math.max(...xs);
  const values = points.map((p) => p.value);
  const ticks = niceTicks(Math.min(...values), Math.max(...values), 3);
  const lo = ticks[0];
  const hi = ticks[ticks.length - 1];

  const px = (x: number) => (maxX === minX ? M.left + plotW / 2 : M.left + ((x - minX) / (maxX - minX)) * plotW);
  const py = (v: number) => M.top + plotH - ((v - lo) / (hi - lo)) * plotH;

  const scrub = useScrub(points.length, (clientX) => {
    const left = wrapRef.current?.getBoundingClientRect().left ?? 0;
    const target = clientX - left;
    let best = 0;
    points.forEach((p, i) => {
      if (Math.abs(px(p.x) - target) < Math.abs(px(points[best].x) - target)) best = i;
    });
    return best;
  });
  const last = points.length - 1;
  const shown = scrub.active ?? last;
  const path = points.map((p, i) => `${i === 0 ? 'M' : 'L'}${px(p.x).toFixed(1)},${py(p.value).toFixed(1)}`).join('');

  // First, middle and last position on the time axis, where they fit.
  const xTicks = maxX === minX ? [minX] : plotW > 220 && maxX - minX >= 4 ? [minX, Math.round((minX + maxX) / 2), maxX] : [minX, maxX];

  return (
    <div className="chart" ref={scrub.ref}>
      <p className="chart-readout" aria-live="polite">
        <strong>{points[shown] ? format(points[shown].value) : '–'}</strong>
        <span>{points[shown]?.caption}</span>
      </p>
      <div
        className="chart-plot"
        ref={wrapRef}
        tabIndex={0}
        role="group"
        aria-label={`${ariaLabel}. Use the arrow keys to read single values.`}
        {...scrub.handlers}
      >
        {width > 0 && points.length > 0 && (
          <svg width={width} height={HEIGHT} aria-hidden="true">
            {ticks.map((t) => (
              <g key={t}>
                <line className="chart-grid" x1={M.left} x2={width - M.right} y1={py(t)} y2={py(t)} />
                <text className="chart-tick" x={M.left - 6} y={py(t)} dy="0.32em" textAnchor="end">
                  {formatTick(t)}
                </text>
              </g>
            ))}
            {xTicks.map((x, i) => (
              <text
                key={x}
                className="chart-tick"
                x={px(x)}
                y={HEIGHT - 6}
                textAnchor={xTicks.length === 1 ? 'middle' : i === 0 ? 'start' : i === xTicks.length - 1 ? 'end' : 'middle'}
              >
                {xLabel(x)}
              </text>
            ))}
            {scrub.active !== null && (
              <line className="chart-crosshair" x1={px(points[shown].x)} x2={px(points[shown].x)} y1={M.top} y2={M.top + plotH} />
            )}
            <path className="chart-line" d={path} />
            {points.length <= 16 &&
              points.map((p, i) => <circle key={i} className="chart-point" cx={px(p.x)} cy={py(p.value)} r={2.5} />)}
            <circle className="chart-dot" cx={px(points[shown].x)} cy={py(points[shown].value)} r={5} />
          </svg>
        )}
      </div>
      <details className="chart-table">
        <summary>Show as table</summary>
        <table>
          <thead>
            <tr>
              <th scope="col">{xHeading}</th>
              <th scope="col">{valueLabel}</th>
            </tr>
          </thead>
          <tbody>
            {points
              .toReversed()
              .map((p, i) => (
                <tr key={i}>
                  <td>{p.caption}</td>
                  <td>{format(p.value)}</td>
                </tr>
              ))}
          </tbody>
        </table>
      </details>
    </div>
  );
}
