import { niceTicks, useScrub, useWidth } from './chart';

export interface Bar {
  /** Short label for the x axis. */
  tick: string;
  /** Longer description for the readout and the table. */
  caption: string;
  value: number;
  /** Drawn lighter, e.g. a period that is still in progress. */
  soft?: boolean;
}

interface Props {
  bars: Bar[];
  /** Formats a value for the readout and the table, unit included. */
  format: (value: number) => string;
  /** Formats an axis tick, no unit. */
  formatTick: (value: number) => string;
  /** Column heading for the table view. */
  valueLabel: string;
  ariaLabel: string;
}

const HEIGHT = 176;
const M = { top: 8, right: 4, bottom: 22, left: 38 };
const MAX_BAR = 24;
const TICK_LABEL_WIDTH = 46;
/** Half the width of the widest tick label, to keep edge labels inside the chart. */
const TICK_HALF = 20;

/** Rounded at the data end, square on the baseline. */
function barPath(x: number, y: number, w: number, h: number): string {
  const r = Math.min(4, h, w / 2);
  return `M${x},${y + h}V${y + r}Q${x},${y} ${x + r},${y}H${x + w - r}Q${x + w},${y} ${x + w},${y + r}V${y + h}Z`;
}

export function BarChart({ bars, format, formatTick, valueLabel, ariaLabel }: Props) {
  const [wrapRef, width] = useWidth<HTMLDivElement>();
  const plotW = Math.max(0, width - M.left - M.right);
  const plotH = HEIGHT - M.top - M.bottom;
  const band = bars.length > 0 ? plotW / bars.length : 0;
  const barW = Math.max(2, Math.min(MAX_BAR, band - 2, Math.max(band * 0.76, 6)));

  const maxValue = Math.max(0, ...bars.map((b) => b.value));
  const ticks = niceTicks(0, maxValue > 0 ? maxValue : 1, 3);
  const top = ticks[ticks.length - 1];
  const y = (v: number) => M.top + plotH - (v / top) * plotH;

  const scrub = useScrub(bars.length, (clientX) => {
    const left = wrapRef.current?.getBoundingClientRect().left ?? 0;
    const i = Math.floor((clientX - left - M.left) / (band || 1));
    return Math.max(0, Math.min(bars.length - 1, i));
  });
  const shown = scrub.active ?? bars.length - 1;
  const every = Math.max(1, Math.ceil(TICK_LABEL_WIDTH / (band || 1)));

  return (
    <div className="chart" ref={scrub.ref}>
      <p className="chart-readout" aria-live="polite">
        <strong>{bars[shown] ? format(bars[shown].value) : '–'}</strong>
        <span>{bars[shown]?.caption}</span>
      </p>
      <div
        className="chart-plot"
        ref={wrapRef}
        tabIndex={0}
        role="group"
        aria-label={`${ariaLabel}. Use the arrow keys to read single values.`}
        {...scrub.handlers}
      >
        {width > 0 && (
          <svg width={width} height={HEIGHT} aria-hidden="true">
            {ticks.map((t) => (
              <g key={t}>
                <line className={t === 0 ? 'chart-axis' : 'chart-grid'} x1={M.left} x2={width - M.right} y1={y(t)} y2={y(t)} />
                <text className="chart-tick" x={M.left - 6} y={y(t)} dy="0.32em" textAnchor="end">
                  {formatTick(t)}
                </text>
              </g>
            ))}
            {bars.map((b, i) => {
              const cx = M.left + band * (i + 0.5);
              const h = b.value > 0 ? Math.max(2, M.top + plotH - y(b.value)) : 0;
              const dim = scrub.active !== null && scrub.active !== i;
              return (
                <g key={i}>
                  {h > 0 && (
                    <path
                      className={`chart-bar${b.soft ? ' is-soft' : ''}${dim ? ' is-dim' : ''}`}
                      d={barPath(cx - barW / 2, M.top + plotH - h, barW, h)}
                    />
                  )}
                  {(bars.length - 1 - i) % every === 0 && (
                    <text
                      className="chart-tick"
                      x={Math.max(M.left + TICK_HALF, Math.min(width - TICK_HALF, cx))}
                      y={HEIGHT - 6}
                      textAnchor="middle"
                    >
                      {b.tick}
                    </text>
                  )}
                </g>
              );
            })}
          </svg>
        )}
      </div>
      <details className="chart-table">
        <summary>Show as table</summary>
        <table>
          <thead>
            <tr>
              <th scope="col">Week</th>
              <th scope="col">{valueLabel}</th>
            </tr>
          </thead>
          <tbody>
            {bars
              .slice()
              .reverse()
              .map((b, i) => (
                <tr key={i}>
                  <td>{b.caption}</td>
                  <td>{format(b.value)}</td>
                </tr>
              ))}
          </tbody>
        </table>
      </details>
    </div>
  );
}
